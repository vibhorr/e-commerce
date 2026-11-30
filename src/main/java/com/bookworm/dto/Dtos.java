package com.bookworm.dto;

import com.bookworm.entity.BookFormat;
import com.bookworm.entity.OrderStatus;
import com.bookworm.entity.PaymentMethod;
import com.bookworm.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import javax.validation.Valid;
import javax.validation.constraints.Email;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Request and response models, mirroring the schemas in bookworm-openapi.yaml. */
public final class Dtos {

    private Dtos() {
    }

    // ------------------------------------------------------------------ requests

    @Getter
    @Setter
    public static class RegisterRequest {
        @NotBlank
        private String firstName;
        @NotBlank
        private String lastName;
        @NotBlank
        @Email
        private String email;
        private String phone;
        @NotBlank
        @Size(min = 8)
        private String password;
    }

    @Getter
    @Setter
    public static class LoginRequest {
        @NotBlank
        @Email
        private String email;
        @NotBlank
        private String password;
    }

    @Getter
    @Setter
    public static class ReviewRequest {
        @Min(1)
        @Max(5)
        private int rating;
        @Size(max = 100)
        private String comment;
    }

    @Getter
    @Setter
    public static class CartItemRequest {
        @NotNull
        private Long bookId;
        @Min(1)
        @Max(10)
        private int quantity = 1;
    }

    @Getter
    @Setter
    public static class QuantityRequest {
        @Min(1)
        @Max(10)
        private int quantity;
    }

    @Getter
    @Setter
    public static class CouponRequest {
        @NotBlank
        private String code;
    }

    @Getter
    @Setter
    public static class AddressRequest {
        @NotBlank
        private String firstName;
        @NotBlank
        private String lastName;
        @NotBlank
        private String addressLine;
        @NotBlank
        @Email
        private String email;
        @NotBlank
        private String city;
        @NotBlank
        private String pin;
        @NotBlank
        private String phone;
        @NotBlank
        private String state;
        @NotBlank
        private String country;
        private boolean saved;
    }

    @Getter
    @Setter
    public static class PlaceOrderRequest {
        private Long addressId;
        @Valid
        private AddressRequest address;
        private boolean redeemGiftPoints;
    }

    /** Card number and CVV are only read to validate the payment; they are never stored or returned. */
    @Getter
    @Setter
    public static class CardDetails {
        @NotBlank
        private String number;
        @NotBlank
        private String nameOnCard;
        @NotBlank
        private String cvv;
        @NotBlank
        private String expiry;
    }

    @Getter
    @Setter
    public static class PaymentRequest {
        @NotNull
        private PaymentMethod method;
        @Valid
        private CardDetails card;
        private String upiId;
        private String walletId;
    }

    // ----------------------------------------------------------------- responses

    @Getter
    @Builder
    public static class ErrorDto {
        private OffsetDateTime timestamp;
        private int status;
        private String error;
        private String message;
    }

    @Getter
    @Builder
    public static class AuthTokenDto {
        private String accessToken;
        private String tokenType;
        private long expiresIn;
    }

    @Getter
    @Builder
    public static class UserDto {
        private Long id;
        private String firstName;
        private String lastName;
        private String email;
        private String phone;
    }

    @Getter
    @Builder
    public static class GiftPointsDto {
        private int balance;
        private BigDecimal value;
    }

    @Getter
    @Builder
    public static class CategoryDto {
        private Long id;
        private String name;
    }

    @Getter
    @Builder
    public static class PublisherDto {
        private Long id;
        private String name;
    }

    @Getter
    @Builder
    public static class AuthorSummary {
        private Long id;
        private String name;
    }

    @Getter
    @Builder
    public static class AuthorDto {
        private Long id;
        private String name;
        private String photoUrl;
        private String bio;
        private boolean followed;
        private List<BookSummary> books;
    }

    @Getter
    @SuperBuilder
    public static class BookSummary {
        private Long id;
        private String title;
        private AuthorSummary author;
        private String coverUrl;
        private BookFormat format;
        private List<String> genres;
        private BigDecimal price;
        private LocalDate estimatedDeliveryDate;
    }

    @Getter
    @SuperBuilder
    public static class BookDetail extends BookSummary {
        private String description;
        private String backCoverUrl;
        private PublisherDto publisher;
        private List<CategoryDto> categories;
        private String language;
        private double averageRating;
        private int copiesSold;
        private boolean inWishlist;
    }

    @Getter
    @Builder
    public static class PageDto<T> {
        private List<T> content;
        private int page;
        private int size;
        private long totalElements;
        private int totalPages;
    }

    @Getter
    @Builder
    public static class ReviewDto {
        private Long id;
        private Long bookId;
        private String reviewerName;
        private int rating;
        private String comment;
        private OffsetDateTime createdAt;
    }

    @Getter
    @Builder
    public static class CartItemDto {
        private BookSummary book;
        private int quantity;
        private BigDecimal lineTotal;
    }

    /** Matches the Grand Total panel of the cart wireframe. */
    @Getter
    @Builder
    public static class PriceBreakdown {
        private int itemCount;
        private BigDecimal subtotal;
        private BigDecimal tax;
        private BigDecimal deliveryCharges;
        private String couponCode;
        private BigDecimal couponDiscount;
        private BigDecimal giftPointsDiscount;
        private BigDecimal totalAmount;
    }

    @Getter
    @Builder
    public static class CartDto {
        private List<CartItemDto> items;
        private List<BookSummary> recommendations;
        private PriceBreakdown totals;
    }

    @Getter
    @Builder
    public static class AddressDto {
        private Long id;
        private String firstName;
        private String lastName;
        private String addressLine;
        private String email;
        private String city;
        private String pin;
        private String phone;
        private String state;
        private String country;
        private boolean saved;
    }

    @Getter
    @Builder
    public static class OrderItemDto {
        private BookSummary book;
        private int quantity;
        private BigDecimal unitPrice;
        private LocalDate estimatedDeliveryDate;
    }

    @Getter
    @Builder
    public static class PaymentDto {
        private Long id;
        private Long orderId;
        private PaymentMethod method;
        private BigDecimal amount;
        private PaymentStatus status;
        private String cardLast4;
        private OffsetDateTime paidAt;
        private String message;
    }

    @Getter
    @Builder
    public static class OrderDto {
        private Long id;
        private OrderStatus status;
        private OffsetDateTime placedAt;
        private OffsetDateTime cancellableUntil;
        private List<OrderItemDto> items;
        private AddressDto deliveryAddress;
        private PriceBreakdown totals;
        private PaymentDto payment;
    }
}
