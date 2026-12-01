package com.narts.backend.order;

import com.narts.backend.book.Book;
import com.narts.backend.book.BookRepository;
import com.narts.backend.order.OrderDtos.OrderItemRequest;
import com.narts.backend.order.OrderDtos.OrderResponse;
import com.narts.backend.order.OrderDtos.PlaceOrderRequest;
import com.narts.backend.user.Role;
import com.narts.backend.user.User;
import com.narts.backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final Long USER_ID = 1L;
    private static final BigDecimal DELIVERY_FEE = new BigDecimal("8.00");
    private static final BigDecimal FREE_DELIVERY_THRESHOLD = new BigDecimal("99.00");

    @Mock
    private OrderRepository orders;

    @Mock
    private BookRepository books;

    @Mock
    private UserRepository users;

    @Mock
    private ApplicationEventPublisher events;

    private OrderService service;
    private User customer;

    @BeforeEach
    void setUp() {
        service = new OrderService(orders, books, users, events, DELIVERY_FEE, FREE_DELIVERY_THRESHOLD);
        customer = new User("Sara", "sara@example.com", "+216 20 000 000", "Tunis", "hash", Role.CUSTOMER);
    }

    private static Book book(long id, String title, String price, int stock) {
        Book book = new Book(title, null, new BigDecimal(price), null, stock);
        book.setId(id);
        return book;
    }

    private static PlaceOrderRequest request(OrderItemRequest... items) {
        return new PlaceOrderRequest(Arrays.asList(items), "  Sara  ", " +216 20 000 000 ", " Tunis ", "  ");
    }

    private static OrderItemRequest item(long bookId, int quantity) {
        return new OrderItemRequest(bookId, quantity);
    }

    private static void assertStatus(Throwable thrown, HttpStatus expected) {
        assertThat(thrown).isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode()).isEqualTo(expected));
    }

    @Nested
    class PlaceOrder {

        private void givenCustomerAndBooks(Book... lockedBooks) {
            when(users.findById(USER_ID)).thenReturn(Optional.of(customer));
            when(books.findAllForUpdate(anyCollection())).thenReturn(List.of(lockedBooks));
        }

        private void givenOrderIsSaved() {
            when(orders.save(any(CustomerOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
        }

        @Test
        void chargesDeliveryBelowThresholdAndTakesBooksOutOfStock() {
            Book forest = book(10, "Forêt magique", "12.90", 25);
            givenCustomerAndBooks(forest);
            givenOrderIsSaved();

            OrderResponse response = service.place(USER_ID, request(item(10, 2)));

            assertThat(response.subtotal()).isEqualByComparingTo("25.80");
            assertThat(response.deliveryFee()).isEqualByComparingTo("8.00");
            assertThat(response.total()).isEqualByComparingTo("33.80");
            assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
            assertThat(response.paymentMethod()).isEqualTo(OrderService.PAYMENT_METHOD);
            assertThat(forest.getStock()).isEqualTo(23);
            verify(events).publishEvent(any(OrderPlacedEvent.class));
        }

        @Test
        void deliveryIsFreeWhenSubtotalReachesThreshold() {
            givenCustomerAndBooks(book(10, "Mandalas zen", "33.00", 10));
            givenOrderIsSaved();

            OrderResponse response = service.place(USER_ID, request(item(10, 3)));

            assertThat(response.subtotal()).isEqualByComparingTo("99.00");
            assertThat(response.deliveryFee()).isEqualByComparingTo("0");
            assertThat(response.total()).isEqualByComparingTo("99.00");
        }

        @Test
        void addsUpQuantitiesOfTheSameBook() {
            Book ocean = book(10, "Rêves d'océan", "11.50", 10);
            givenCustomerAndBooks(ocean);
            givenOrderIsSaved();

            OrderResponse response = service.place(USER_ID, request(item(10, 2), item(10, 3)));

            assertThat(response.items()).singleElement()
                    .satisfies(line -> assertThat(line.quantity()).isEqualTo(5));
            assertThat(ocean.getStock()).isEqualTo(5);
        }

        @Test
        void trimsCustomerDetailsAndDropsBlankNote() {
            givenCustomerAndBooks(book(10, "Forêt magique", "12.90", 25));
            givenOrderIsSaved();

            OrderResponse response = service.place(USER_ID, request(item(10, 1)));

            assertThat(response.customerName()).isEqualTo("Sara");
            assertThat(response.phone()).isEqualTo("+216 20 000 000");
            assertThat(response.address()).isEqualTo("Tunis");
            assertThat(response.note()).isNull();
        }

        @Test
        void rejectsOrderWhenStockIsInsufficient() {
            Book mandalas = book(10, "Mandalas zen", "14.00", 1);
            givenCustomerAndBooks(mandalas);

            Throwable thrown = catchThrowable(
                    () -> service.place(USER_ID, request(item(10, 2))));

            assertStatus(thrown, HttpStatus.CONFLICT);
            assertThat(thrown).hasMessageContaining("Mandalas zen");
            assertThat(mandalas.getStock()).isEqualTo(1);
            verify(orders, never()).save(any());
            verifyNoInteractions(events);
        }

        @Test
        void rejectsBookThatNoLongerExists() {
            givenCustomerAndBooks();

            Throwable thrown = catchThrowable(
                    () -> service.place(USER_ID, request(item(99, 1))));

            assertStatus(thrown, HttpStatus.NOT_FOUND);
            verify(orders, never()).save(any());
        }

        @Test
        void rejectsMoreThanMaxQuantityOnceDuplicatesAreAddedUp() {
            givenCustomerAndBooks(book(10, "Forêt magique", "12.90", 100));

            Throwable thrown = catchThrowable(
                    () -> service.place(USER_ID, request(item(10, 15), item(10, 10))));

            assertStatus(thrown, HttpStatus.BAD_REQUEST);
            verify(orders, never()).save(any());
        }

        @Test
        void rejectsUnknownUser() {
            when(users.findById(USER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.place(USER_ID, request(item(10, 1))))
                    .satisfies(thrown -> assertStatus(thrown, HttpStatus.UNAUTHORIZED));
            verifyNoInteractions(books, orders, events);
        }
    }

    @Nested
    class UpdateStatus {

        private CustomerOrder order(OrderStatus status, Book book, int quantity) {
            CustomerOrder order = new CustomerOrder(customer, "Sara", "+216 20 000 000", "Tunis", null, DELIVERY_FEE);
            order.addItem(new OrderItem(book, quantity));
            order.setStatus(status);
            return order;
        }

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
                "PENDING, CONFIRMED",
                "CONFIRMED, SHIPPED",
                "SHIPPED, DELIVERED"
        })
        void movesOrderAlongItsLifeCycle(OrderStatus from, OrderStatus to) {
            Book book = book(10, "Forêt magique", "12.90", 5);
            when(orders.findById(7L)).thenReturn(Optional.of(order(from, book, 2)));

            OrderResponse response = service.updateStatus(7L, to);

            assertThat(response.status()).isEqualTo(to);
            assertThat(book.getStock()).isEqualTo(5);
        }

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
                "PENDING, SHIPPED",
                "PENDING, DELIVERED",
                "CONFIRMED, PENDING",
                "DELIVERED, CANCELLED",
                "CANCELLED, CONFIRMED"
        })
        void rejectsForbiddenTransition(OrderStatus from, OrderStatus to) {
            CustomerOrder order = order(from, book(10, "Forêt magique", "12.90", 5), 2);
            when(orders.findById(7L)).thenReturn(Optional.of(order));

            assertThatThrownBy(() -> service.updateStatus(7L, to))
                    .satisfies(thrown -> assertStatus(thrown, HttpStatus.CONFLICT));
            assertThat(order.getStatus()).isEqualTo(from);
        }

        @Test
        void cancellingPutsBooksBackInStock() {
            Book book = book(10, "Forêt magique", "12.90", 5);
            when(orders.findById(7L)).thenReturn(Optional.of(order(OrderStatus.CONFIRMED, book, 2)));
            when(books.findAllForUpdate(List.of(10L))).thenReturn(List.of(book));

            OrderResponse response = service.updateStatus(7L, OrderStatus.CANCELLED);

            assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
            assertThat(book.getStock()).isEqualTo(7);
        }

        @Test
        void sameStatusChangesNothing() {
            Book book = book(10, "Forêt magique", "12.90", 5);
            when(orders.findById(7L)).thenReturn(Optional.of(order(OrderStatus.SHIPPED, book, 2)));

            OrderResponse response = service.updateStatus(7L, OrderStatus.SHIPPED);

            assertThat(response.status()).isEqualTo(OrderStatus.SHIPPED);
            verifyNoInteractions(books);
        }

        @Test
        void unknownOrderIsNotFound() {
            when(orders.findById(7L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.updateStatus(7L, OrderStatus.CONFIRMED))
                    .satisfies(thrown -> assertStatus(thrown, HttpStatus.NOT_FOUND));
        }
    }
}
