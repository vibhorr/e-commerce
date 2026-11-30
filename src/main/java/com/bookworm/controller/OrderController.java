package com.bookworm.controller;

import com.bookworm.dto.Dtos.CartDto;
import com.bookworm.dto.Dtos.OrderDto;
import com.bookworm.dto.Dtos.PageDto;
import com.bookworm.dto.Dtos.PaymentDto;
import com.bookworm.dto.Dtos.PaymentRequest;
import com.bookworm.dto.Dtos.PlaceOrderRequest;
import com.bookworm.entity.PaymentStatus;
import com.bookworm.service.CartService;
import com.bookworm.service.OrderService;
import com.bookworm.service.PaymentService;
import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Validated
public class OrderController {

    private final OrderService orderService;
    private final PaymentService paymentService;
    private final CartService cartService;

    @GetMapping("/orders")
    public PageDto<OrderDto> list(@AuthenticationPrincipal Long userId,
                                  @RequestParam(defaultValue = "0") @Min(0) int page,
                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orderService.list(userId, page, size);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDto place(@AuthenticationPrincipal Long userId, @Valid @RequestBody PlaceOrderRequest request) {
        return orderService.place(userId, request);
    }

    @GetMapping("/orders/{orderId}")
    public OrderDto get(@AuthenticationPrincipal Long userId, @PathVariable Long orderId) {
        return orderService.get(userId, orderId);
    }

    @PostMapping("/orders/{orderId}/cancel")
    public OrderDto cancel(@AuthenticationPrincipal Long userId, @PathVariable Long orderId) {
        return orderService.cancel(userId, orderId);
    }

    @PostMapping("/orders/{orderId}/buy-again")
    public CartDto buyAgain(@AuthenticationPrincipal Long userId, @PathVariable Long orderId) {
        return cartService.buyAgain(userId, orderId);
    }

    @PostMapping("/orders/{orderId}/payments")
    public ResponseEntity<PaymentDto> pay(@AuthenticationPrincipal Long userId, @PathVariable Long orderId,
                                          @Valid @RequestBody PaymentRequest request) {
        PaymentDto payment = paymentService.pay(userId, orderId, request);
        HttpStatus status = payment.getStatus() == PaymentStatus.SUCCESS
                ? HttpStatus.CREATED : HttpStatus.PAYMENT_REQUIRED;
        return ResponseEntity.status(status).body(payment);
    }

    @GetMapping("/orders/{orderId}/payments")
    public PaymentDto getPayment(@AuthenticationPrincipal Long userId, @PathVariable Long orderId) {
        return paymentService.get(userId, orderId);
    }
}
