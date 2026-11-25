package com.narts.backend.order;

import com.narts.backend.book.Book;
import com.narts.backend.book.BookRepository;
import com.narts.backend.order.OrderDtos.OrderItemRequest;
import com.narts.backend.order.OrderDtos.OrderResponse;
import com.narts.backend.order.OrderDtos.PlaceOrderRequest;
import com.narts.backend.user.User;
import com.narts.backend.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.narts.backend.order.OrderStatus.CANCELLED;
import static com.narts.backend.order.OrderStatus.CONFIRMED;
import static com.narts.backend.order.OrderStatus.DELIVERED;
import static com.narts.backend.order.OrderStatus.PENDING;
import static com.narts.backend.order.OrderStatus.SHIPPED;

@Service
public class OrderService {

    public static final String PAYMENT_METHOD = "CASH_ON_DELIVERY";

    /** Which status an order may move to from each status. */
    private static final Map<OrderStatus, Set<OrderStatus>> TRANSITIONS = Map.of(
            PENDING, EnumSet.of(CONFIRMED, CANCELLED),
            CONFIRMED, EnumSet.of(SHIPPED, CANCELLED),
            SHIPPED, EnumSet.of(DELIVERED, CANCELLED),
            DELIVERED, EnumSet.noneOf(OrderStatus.class),
            CANCELLED, EnumSet.noneOf(OrderStatus.class));

    private final OrderRepository orders;
    private final BookRepository books;
    private final UserRepository users;
    private final ApplicationEventPublisher events;
    private final BigDecimal deliveryFee;
    private final BigDecimal freeDeliveryThreshold;

    public OrderService(OrderRepository orders, BookRepository books, UserRepository users,
                        ApplicationEventPublisher events,
                        @Value("${app.order.delivery-fee}") BigDecimal deliveryFee,
                        @Value("${app.order.free-delivery-threshold}") BigDecimal freeDeliveryThreshold) {
        this.orders = orders;
        this.books = books;
        this.users = users;
        this.events = events;
        this.deliveryFee = deliveryFee;
        this.freeDeliveryThreshold = freeDeliveryThreshold;
    }

    public BigDecimal deliveryFee() {
        return deliveryFee;
    }

    public BigDecimal freeDeliveryThreshold() {
        return freeDeliveryThreshold;
    }

    /** Delivery is free when the books cost at least the threshold. */
    private BigDecimal deliveryFeeFor(BigDecimal subtotal) {
        return subtotal.compareTo(freeDeliveryThreshold) >= 0 ? BigDecimal.ZERO : deliveryFee;
    }

    /**
     * Places an order: checks stock, takes the books out of stock and stores the order, all in one transaction.
     * Prices always come from the database, never from the client.
     */
    @Transactional
    public OrderResponse place(Long userId, PlaceOrderRequest request) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        // The same book may appear twice in the request: add the quantities up.
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (OrderItemRequest item : request.items()) {
            quantities.merge(item.bookId(), item.quantity(), Integer::sum);
        }

        Map<Long, Book> lockedBooks = books.findAllForUpdate(quantities.keySet()).stream()
                .collect(Collectors.toMap(Book::getId, Function.identity()));

        CustomerOrder order = new CustomerOrder(user, request.customerName().trim(), request.phone().trim(),
                request.address().trim(), blankToNull(request.note()), deliveryFee);

        quantities.forEach((bookId, quantity) -> {
            Book book = lockedBooks.get(bookId);
            if (book == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Un livre de votre panier n'existe plus. Retirez-le puis réessayez.");
            }
            if (quantity > OrderDtos.MAX_QUANTITY_PER_BOOK) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Maximum " + OrderDtos.MAX_QUANTITY_PER_BOOK + " exemplaires par livre.");
            }
            if (book.getStock() < quantity) {
                String left = book.getStock() == 0 ? "il est en rupture de stock"
                        : "il n'en reste que " + book.getStock();
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Stock insuffisant pour « " + book.getTitle() + " » : " + left + ".");
            }
            book.setStock(book.getStock() - quantity);
            order.addItem(new OrderItem(book, quantity));
        });
        order.setDeliveryFee(deliveryFeeFor(order.getSubtotal()));

        OrderResponse response = OrderResponse.from(orders.save(order));
        events.publishEvent(new OrderPlacedEvent(response, user.getEmail()));
        return response;
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findForUser(Long userId) {
        return orders.findByUserIdOrderByCreatedAtDesc(userId).stream().map(OrderResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findAll() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(OrderResponse::from).toList();
    }

    /** Admin: moves an order along its life cycle. Cancelling puts its books back in stock. */
    @Transactional
    public OrderResponse updateStatus(Long orderId, OrderStatus newStatus) {
        CustomerOrder order = orders.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commande introuvable"));
        if (order.getStatus() == newStatus) {
            return OrderResponse.from(order);
        }
        if (!TRANSITIONS.get(order.getStatus()).contains(newStatus)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Impossible de passer une commande " + order.getStatus() + " à " + newStatus + ".");
        }
        if (newStatus == CANCELLED) {
            restock(order);
        }
        order.setStatus(newStatus);
        return OrderResponse.from(order);
    }

    private void restock(CustomerOrder order) {
        List<Long> bookIds = order.getItems().stream()
                .filter(item -> item.getBook() != null)
                .map(item -> item.getBook().getId())
                .toList();
        Map<Long, Book> lockedBooks = books.findAllForUpdate(bookIds).stream()
                .collect(Collectors.toMap(Book::getId, Function.identity()));
        for (OrderItem item : order.getItems()) {
            if (item.getBook() != null) {
                Book book = lockedBooks.get(item.getBook().getId());
                if (book != null) {
                    book.setStock(book.getStock() + item.getQuantity());
                }
            }
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
