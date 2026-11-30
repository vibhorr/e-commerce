package com.bookworm.controller;

import com.bookworm.dto.Dtos.CartDto;
import com.bookworm.dto.Dtos.CartItemRequest;
import com.bookworm.dto.Dtos.CouponRequest;
import com.bookworm.dto.Dtos.QuantityRequest;
import com.bookworm.service.CartService;
import javax.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping("/cart")
    public CartDto get(@AuthenticationPrincipal Long userId) {
        return cartService.get(userId);
    }

    @DeleteMapping("/cart")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal Long userId) {
        cartService.clear(userId);
    }

    @PostMapping("/cart/items")
    public CartDto addItem(@AuthenticationPrincipal Long userId, @Valid @RequestBody CartItemRequest request) {
        return cartService.addItem(userId, request);
    }

    @PutMapping("/cart/items/{bookId}")
    public CartDto setQuantity(@AuthenticationPrincipal Long userId, @PathVariable Long bookId,
                               @Valid @RequestBody QuantityRequest request) {
        return cartService.setQuantity(userId, bookId, request.getQuantity());
    }

    @DeleteMapping("/cart/items/{bookId}")
    public CartDto removeItem(@AuthenticationPrincipal Long userId, @PathVariable Long bookId) {
        return cartService.removeItem(userId, bookId);
    }

    @PutMapping("/cart/coupon")
    public CartDto applyCoupon(@AuthenticationPrincipal Long userId, @Valid @RequestBody CouponRequest request) {
        return cartService.applyCoupon(userId, request.getCode());
    }

    @DeleteMapping("/cart/coupon")
    public CartDto removeCoupon(@AuthenticationPrincipal Long userId) {
        return cartService.removeCoupon(userId);
    }
}
