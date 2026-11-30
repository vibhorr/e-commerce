package com.bookworm.service;

import com.bookworm.dto.Dtos.AddressDto;
import com.bookworm.dto.Dtos.AuthorSummary;
import com.bookworm.dto.Dtos.BookDetail;
import com.bookworm.dto.Dtos.BookSummary;
import com.bookworm.dto.Dtos.CategoryDto;
import com.bookworm.dto.Dtos.OrderDto;
import com.bookworm.dto.Dtos.OrderItemDto;
import com.bookworm.dto.Dtos.PaymentDto;
import com.bookworm.dto.Dtos.PriceBreakdown;
import com.bookworm.dto.Dtos.PublisherDto;
import com.bookworm.dto.Dtos.ReviewDto;
import com.bookworm.dto.Dtos.UserDto;
import com.bookworm.entity.Address;
import com.bookworm.entity.Author;
import com.bookworm.entity.Book;
import com.bookworm.entity.Order;
import com.bookworm.entity.Payment;
import com.bookworm.entity.Review;
import com.bookworm.entity.User;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class Mapper {

    public static final int CANCEL_WINDOW_HOURS = 48;

    private final int deliveryDays;

    public Mapper(@Value("${bookworm.delivery-days}") int deliveryDays) {
        this.deliveryDays = deliveryDays;
    }

    private OffsetDateTime odt(LocalDateTime t) {
        return t == null ? null : t.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    public LocalDate estimatedDelivery() {
        return LocalDate.now().plusDays(deliveryDays);
    }

    public UserDto toDto(User u) {
        return UserDto.builder().id(u.getId()).firstName(u.getFirstName()).lastName(u.getLastName())
                .email(u.getEmail()).phone(u.getPhone()).build();
    }

    public AuthorSummary toSummary(Author a) {
        return AuthorSummary.builder().id(a.getId()).name(a.getName()).build();
    }

    public BookSummary toSummary(Book b) {
        return BookSummary.builder()
                .id(b.getId()).title(b.getTitle())
                .author(b.getAuthor() == null ? null : toSummary(b.getAuthor()))
                .coverUrl(b.getCoverUrl()).format(b.getFormat())
                .genres(new ArrayList<>(b.getGenres()))
                .price(b.getPrice()).estimatedDeliveryDate(estimatedDelivery())
                .build();
    }

    public BookDetail toDetail(Book b, boolean inWishlist) {
        return BookDetail.builder()
                .id(b.getId()).title(b.getTitle())
                .author(b.getAuthor() == null ? null : toSummary(b.getAuthor()))
                .coverUrl(b.getCoverUrl()).format(b.getFormat())
                .genres(new ArrayList<>(b.getGenres()))
                .price(b.getPrice()).estimatedDeliveryDate(estimatedDelivery())
                .description(b.getDescription()).backCoverUrl(b.getBackCoverUrl())
                .publisher(b.getPublisher() == null ? null
                        : PublisherDto.builder().id(b.getPublisher().getId()).name(b.getPublisher().getName()).build())
                .categories(b.getCategories().stream()
                        .map(c -> CategoryDto.builder().id(c.getId()).name(c.getName()).build())
                        .collect(Collectors.toList()))
                .language(b.getLanguage()).averageRating(b.getAverageRating())
                .copiesSold(b.getCopiesSold()).inWishlist(inWishlist)
                .build();
    }

    public ReviewDto toDto(Review r) {
        return ReviewDto.builder().id(r.getId()).bookId(r.getBook().getId())
                .reviewerName(r.getUser().getFirstName() + " " + r.getUser().getLastName())
                .rating(r.getRating()).comment(r.getComment()).createdAt(odt(r.getCreatedAt())).build();
    }

    public AddressDto toDto(Address a) {
        return AddressDto.builder().id(a.getId()).firstName(a.getFirstName()).lastName(a.getLastName())
                .addressLine(a.getAddressLine()).email(a.getEmail()).city(a.getCity()).pin(a.getPin())
                .phone(a.getPhone()).state(a.getState()).country(a.getCountry()).saved(a.isSaved()).build();
    }

    public PaymentDto toDto(Payment p) {
        return PaymentDto.builder().id(p.getId()).orderId(p.getOrder().getId()).method(p.getMethod())
                .amount(p.getAmount()).status(p.getStatus()).cardLast4(p.getCardLast4()).paidAt(odt(p.getPaidAt()))
                .message(p.getStatus() == com.bookworm.entity.PaymentStatus.SUCCESS
                        ? "Your purchase is successful" : "Payment failed")
                .build();
    }

    public OrderDto toDto(Order o) {
        LocalDateTime placed = o.getPlacedAt();
        return OrderDto.builder()
                .id(o.getId()).status(o.getStatus()).placedAt(odt(placed))
                .cancellableUntil(odt(placed == null ? null : placed.plusHours(CANCEL_WINDOW_HOURS)))
                .items(o.getItems().stream().map(i -> OrderItemDto.builder()
                        .book(toSummary(i.getBook())).quantity(i.getQuantity()).unitPrice(i.getUnitPrice())
                        .estimatedDeliveryDate(placed == null ? null : placed.toLocalDate().plusDays(deliveryDays))
                        .build()).collect(Collectors.toList()))
                .deliveryAddress(toDto(o.getDeliveryAddress()))
                .totals(PriceBreakdown.builder()
                        .itemCount(o.getItems().stream().mapToInt(i -> i.getQuantity()).sum())
                        .subtotal(o.getSubtotal()).tax(o.getTax()).deliveryCharges(o.getDeliveryCharges())
                        .couponCode(o.getCouponCode()).couponDiscount(o.getCouponDiscount())
                        .giftPointsDiscount(BigDecimal.valueOf(o.getGiftPointsUsed()))
                        .totalAmount(o.getTotalAmount()).build())
                .payment(o.getPayment() == null ? null : toDto(o.getPayment()))
                .build();
    }
}
