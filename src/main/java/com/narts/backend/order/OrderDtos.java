package com.narts.backend.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Request and response shapes of the order API. */
public final class OrderDtos {

    private OrderDtos() {
    }

    public static final int MAX_QUANTITY_PER_BOOK = 20;

    public record OrderItemRequest(
            @NotNull Long bookId,
            @Min(1) @Max(MAX_QUANTITY_PER_BOOK) int quantity) {
    }

    public record PlaceOrderRequest(
            @NotEmpty @Size(max = 50) List<@Valid @NotNull OrderItemRequest> items,
            @NotBlank @Size(max = 255) String customerName,
            @NotBlank @Pattern(regexp = "^\\+?[0-9 ().-]{6,20}$", message = "doit être un numéro de téléphone valide") String phone,
            @NotBlank @Size(max = 500) String address,
            @Size(max = 500) String note) {
    }

    public record StatusUpdateRequest(@NotNull OrderStatus status) {
    }

    public record PricingResponse(BigDecimal deliveryFee, BigDecimal freeDeliveryThreshold, String paymentMethod,
                                  int maxQuantityPerBook) {
    }

    public record OrderItemResponse(Long bookId, String title, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {

        static OrderItemResponse from(OrderItem item) {
            Long bookId = item.getBook() == null ? null : item.getBook().getId();
            return new OrderItemResponse(bookId, item.getTitle(), item.getUnitPrice(), item.getQuantity(),
                    item.getLineTotal());
        }
    }

    public record OrderResponse(Long id, OrderStatus status, Instant createdAt, String customerName, String phone,
                                String address, String note, List<OrderItemResponse> items, BigDecimal subtotal,
                                BigDecimal deliveryFee, BigDecimal total, String paymentMethod) {

        static OrderResponse from(CustomerOrder order) {
            return new OrderResponse(order.getId(), order.getStatus(), order.getCreatedAt(), order.getCustomerName(),
                    order.getPhone(), order.getAddress(), order.getNote(),
                    order.getItems().stream().map(OrderItemResponse::from).toList(),
                    order.getSubtotal(), order.getDeliveryFee(), order.getTotal(), OrderService.PAYMENT_METHOD);
        }
    }
}
