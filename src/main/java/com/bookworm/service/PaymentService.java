package com.bookworm.service;

import com.bookworm.dto.Dtos.CardDetails;
import com.bookworm.dto.Dtos.PaymentDto;
import com.bookworm.dto.Dtos.PaymentRequest;
import com.bookworm.entity.Order;
import com.bookworm.entity.OrderStatus;
import com.bookworm.entity.Payment;
import com.bookworm.entity.PaymentMethod;
import com.bookworm.entity.PaymentStatus;
import com.bookworm.exception.ApiException;
import com.bookworm.repository.PaymentRepository;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Simulated payment gateway: the request is validated and the payment recorded. Card number and
 * CVV are only inspected here and never persisted; only the last 4 digits are kept.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;
    private final CartService cartService;
    private final Mapper mapper;

    /** @return the payment, with status FAILED when the payment details are invalid */
    public PaymentDto pay(Long userId, Long orderId, PaymentRequest request) {
        Order order = orderService.find(userId, orderId);
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw ApiException.conflict("Order is not awaiting payment");
        }
        validateMethodFields(request);

        Payment payment = paymentRepository.findByOrderId(orderId).orElseGet(() -> {
            Payment created = new Payment();
            created.setOrder(order);
            return created;
        });
        payment.setMethod(request.getMethod());
        payment.setAmount(order.getTotalAmount());
        payment.setPaidAt(LocalDateTime.now());
        payment.setCardLast4(isCard(request.getMethod()) ? last4(request.getCard().getNumber()) : null);

        boolean ok = !isCard(request.getMethod()) || cardIsValid(request.getCard());
        payment.setStatus(ok ? PaymentStatus.SUCCESS : PaymentStatus.FAILED);
        paymentRepository.save(payment);
        order.setPayment(payment);

        if (ok) {
            order.setStatus(OrderStatus.CONFIRMED);
            order.getUser().setGiftPoints(order.getUser().getGiftPoints() - order.getGiftPointsUsed());
            cartService.clear(userId);
        }
        return mapper.toDto(payment);
    }

    @Transactional(readOnly = true)
    public PaymentDto get(Long userId, Long orderId) {
        orderService.find(userId, orderId);
        return mapper.toDto(paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> ApiException.notFound("No payment for this order")));
    }

    private void validateMethodFields(PaymentRequest r) {
        if (isCard(r.getMethod()) && r.getCard() == null) {
            throw ApiException.badRequest("Card details are required");
        }
        if (r.getMethod() == PaymentMethod.UPI && isBlank(r.getUpiId())) {
            throw ApiException.badRequest("upiId is required");
        }
        if (r.getMethod() == PaymentMethod.WALLET && isBlank(r.getWalletId())) {
            throw ApiException.badRequest("walletId is required");
        }
    }

    private boolean isCard(PaymentMethod m) {
        return m == PaymentMethod.CREDIT_CARD || m == PaymentMethod.DEBIT_CARD;
    }

    private boolean cardIsValid(CardDetails card) {
        String number = card.getNumber().replaceAll("[\\s-]", "");
        if (!number.matches("\\d{13,19}") || !card.getCvv().matches("\\d{3,4}")) {
            return false;
        }
        try {
            String[] parts = card.getExpiry().split("/");
            YearMonth expiry = YearMonth.of(Integer.parseInt(parts[1]), Integer.parseInt(parts[0]));
            return !expiry.isBefore(YearMonth.now());
        } catch (DateTimeParseException | ArrayIndexOutOfBoundsException | NumberFormatException e) {
            return false;
        } catch (java.time.DateTimeException e) {
            return false;
        }
    }

    private String last4(String number) {
        String digits = number.replaceAll("\\D", "");
        return digits.length() <= 4 ? digits : digits.substring(digits.length() - 4);
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
