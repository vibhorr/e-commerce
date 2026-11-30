package com.bookworm.service;

import com.bookworm.dto.Dtos.BookSummary;
import com.bookworm.dto.Dtos.CartDto;
import com.bookworm.dto.Dtos.CartItemDto;
import com.bookworm.dto.Dtos.CartItemRequest;
import com.bookworm.entity.Book;
import com.bookworm.entity.CartItem;
import com.bookworm.entity.Order;
import com.bookworm.entity.OrderItem;
import com.bookworm.entity.User;
import com.bookworm.exception.ApiException;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.CartItemRepository;
import com.bookworm.repository.CouponRepository;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CartService {

    private static final int MAX_QUANTITY = 10;

    private final CartItemRepository cartItemRepository;
    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final CouponRepository couponRepository;
    private final OrderRepository orderRepository;
    private final PricingService pricingService;
    private final CatalogueService catalogueService;
    private final Mapper mapper;

    @Transactional(readOnly = true)
    public CartDto get(Long userId) {
        return build(userRepository.getRequired(userId));
    }

    public CartDto addItem(Long userId, CartItemRequest request) {
        User user = userRepository.getRequired(userId);
        Book book = bookRepository.getRequired(request.getBookId());
        CartItem item = cartItemRepository.findByUserIdAndBookId(userId, book.getId()).orElseGet(() -> {
            CartItem created = new CartItem();
            created.setUser(user);
            created.setBook(book);
            return created;
        });
        item.setQuantity(Math.min(MAX_QUANTITY, item.getQuantity() + request.getQuantity()));
        cartItemRepository.save(item);
        return build(user);
    }

    public CartDto setQuantity(Long userId, Long bookId, int quantity) {
        CartItem item = cartItemRepository.findByUserIdAndBookId(userId, bookId)
                .orElseThrow(() -> ApiException.notFound("Book is not in the cart"));
        item.setQuantity(quantity);
        return build(userRepository.getRequired(userId));
    }

    public CartDto removeItem(Long userId, Long bookId) {
        CartItem item = cartItemRepository.findByUserIdAndBookId(userId, bookId)
                .orElseThrow(() -> ApiException.notFound("Book is not in the cart"));
        cartItemRepository.delete(item);
        return build(userRepository.getRequired(userId));
    }

    public void clear(Long userId) {
        cartItemRepository.deleteByUserId(userId);
        userRepository.getRequired(userId).setCartCouponCode(null);
    }

    public CartDto applyCoupon(Long userId, String code) {
        User user = userRepository.getRequired(userId);
        String valid = couponRepository.findByCodeIgnoreCaseAndActiveTrue(code.trim())
                .orElseThrow(() -> ApiException.badRequest("Invalid or expired coupon")).getCode();
        user.setCartCouponCode(valid);
        return build(user);
    }

    public CartDto removeCoupon(Long userId) {
        User user = userRepository.getRequired(userId);
        user.setCartCouponCode(null);
        return build(user);
    }

    /** Buy In Again: add the items of a past order to the cart. */
    public CartDto buyAgain(Long userId, Long orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));
        User user = userRepository.getRequired(userId);
        for (OrderItem oi : order.getItems()) {
            CartItem item = cartItemRepository.findByUserIdAndBookId(userId, oi.getBook().getId()).orElseGet(() -> {
                CartItem created = new CartItem();
                created.setUser(user);
                created.setBook(oi.getBook());
                return created;
            });
            item.setQuantity(Math.min(MAX_QUANTITY, item.getQuantity() + oi.getQuantity()));
            cartItemRepository.save(item);
        }
        return build(user);
    }

    public List<CartItem> items(Long userId) {
        return cartItemRepository.findByUserIdOrderById(userId);
    }

    public BigDecimal subtotal(List<CartItem> items) {
        return items.stream()
                .map(i -> i.getBook().getPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private CartDto build(User user) {
        List<CartItem> items = cartItemRepository.findByUserIdOrderById(user.getId());
        List<CartItemDto> dtos = items.stream().map(i -> CartItemDto.builder()
                .book(mapper.toSummary(i.getBook())).quantity(i.getQuantity())
                .lineTotal(i.getBook().getPrice().multiply(BigDecimal.valueOf(i.getQuantity()))).build())
                .collect(Collectors.toList());
        int count = items.stream().mapToInt(CartItem::getQuantity).sum();
        List<BookSummary> recommendations = catalogueService.recommended(user.getId()).stream()
                .filter(r -> items.stream().noneMatch(i -> i.getBook().getId().equals(r.getId())))
                .collect(Collectors.toList());
        return CartDto.builder()
                .items(dtos)
                .recommendations(recommendations)
                .totals(pricingService.price(count, subtotal(items), user.getCartCouponCode(), 0))
                .build();
    }
}
