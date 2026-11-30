package com.bookworm.service;

import com.bookworm.dto.Dtos.OrderDto;
import com.bookworm.dto.Dtos.PageDto;
import com.bookworm.dto.Dtos.PlaceOrderRequest;
import com.bookworm.dto.Dtos.PriceBreakdown;
import com.bookworm.entity.Address;
import com.bookworm.entity.CartItem;
import com.bookworm.entity.Order;
import com.bookworm.entity.OrderItem;
import com.bookworm.entity.OrderStatus;
import com.bookworm.entity.PaymentStatus;
import com.bookworm.entity.User;
import com.bookworm.exception.ApiException;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final CartService cartService;
    private final AddressService addressService;
    private final PricingService pricingService;
    private final Mapper mapper;

    public OrderDto place(Long userId, PlaceOrderRequest request) {
        User user = userRepository.getRequired(userId);
        List<CartItem> cartItems = cartService.items(userId);
        if (cartItems.isEmpty()) {
            throw ApiException.badRequest("Cart is empty");
        }
        Address address;
        if (request.getAddressId() != null) {
            address = addressService.find(userId, request.getAddressId());
        } else if (request.getAddress() != null) {
            address = addressService.createEntity(userId, request.getAddress());
        } else {
            throw ApiException.badRequest("Provide addressId or address");
        }

        int itemCount = cartItems.stream().mapToInt(CartItem::getQuantity).sum();
        PriceBreakdown price = pricingService.price(itemCount, cartService.subtotal(cartItems),
                user.getCartCouponCode(), request.isRedeemGiftPoints() ? user.getGiftPoints() : 0);

        Order order = new Order();
        order.setUser(user);
        order.setDeliveryAddress(address);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setPlacedAt(LocalDateTime.now());
        order.setSubtotal(price.getSubtotal());
        order.setTax(price.getTax());
        order.setDeliveryCharges(price.getDeliveryCharges());
        order.setCouponCode(price.getCouponCode());
        order.setCouponDiscount(price.getCouponDiscount());
        order.setGiftPointsUsed(price.getGiftPointsDiscount().intValue());
        order.setTotalAmount(price.getTotalAmount());
        for (CartItem ci : cartItems) {
            OrderItem oi = new OrderItem();
            oi.setOrder(order);
            oi.setBook(ci.getBook());
            oi.setQuantity(ci.getQuantity());
            oi.setUnitPrice(ci.getBook().getPrice());
            order.getItems().add(oi);
        }
        return mapper.toDto(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public PageDto<OrderDto> list(Long userId, int page, int size) {
        Page<Order> result = orderRepository.findByUserIdOrderByPlacedAtDesc(userId, PageRequest.of(page, size));
        return PageDto.<OrderDto>builder()
                .content(result.getContent().stream().map(mapper::toDto).collect(Collectors.toList()))
                .page(result.getNumber()).size(result.getSize())
                .totalElements(result.getTotalElements()).totalPages(result.getTotalPages())
                .build();
    }

    @Transactional(readOnly = true)
    public OrderDto get(Long userId, Long orderId) {
        return mapper.toDto(find(userId, orderId));
    }

    public OrderDto cancel(Long userId, Long orderId) {
        Order order = find(userId, orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw ApiException.conflict("Order is already cancelled");
        }
        if (LocalDateTime.now().isAfter(order.getPlacedAt().plusHours(Mapper.CANCEL_WINDOW_HOURS))) {
            throw ApiException.conflict("Orders can only be cancelled within 48 hours of placement");
        }
        if (order.getStatus() == OrderStatus.CONFIRMED && order.getPayment() != null
                && order.getPayment().getStatus() == PaymentStatus.SUCCESS) {
            // Refund the gift points that were redeemed on this order.
            order.getUser().setGiftPoints(order.getUser().getGiftPoints() + order.getGiftPointsUsed());
        }
        order.setStatus(OrderStatus.CANCELLED);
        return mapper.toDto(order);
    }

    public Order find(Long userId, Long orderId) {
        return orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));
    }
}
