package com.narts.backend.order;

import com.narts.backend.order.OrderDtos.OrderResponse;
import com.narts.backend.order.OrderDtos.PlaceOrderRequest;
import com.narts.backend.order.OrderDtos.PricingResponse;
import com.narts.backend.order.OrderDtos.StatusUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Orders paid cash on delivery. Access rules are in SecurityConfig. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /** Public: delivery fee and payment method, so the cart can show the total before login. */
    @GetMapping("/pricing")
    public PricingResponse pricing() {
        return new PricingResponse(orderService.deliveryFee(), orderService.freeDeliveryThreshold(),
                OrderService.PAYMENT_METHOD, OrderDtos.MAX_QUANTITY_PER_BOOK);
    }

    /** Logged-in customer: place an order. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PlaceOrderRequest request) {
        return orderService.place(Long.valueOf(jwt.getSubject()), request);
    }

    /** Logged-in customer: their own orders, newest first. */
    @GetMapping("/mine")
    public List<OrderResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return orderService.findForUser(Long.valueOf(jwt.getSubject()));
    }

    /** Admin: every order, newest first. */
    @GetMapping
    public List<OrderResponse> all() {
        return orderService.findAll();
    }

    /** Admin: change an order's status (cancelling restocks its books). */
    @PatchMapping("/{id}/status")
    public OrderResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        return orderService.updateStatus(id, request.status());
    }
}
