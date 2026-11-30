package com.bookworm.service;

import com.bookworm.dto.Dtos.PriceBreakdown;
import com.bookworm.entity.Coupon;
import com.bookworm.repository.CouponRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Single pricing rule used by the cart, the order and the payment:
 * total = subtotal + tax + deliveryCharges - couponDiscount - giftPointsDiscount.
 */
@Service
public class PricingService {

    private final CouponRepository couponRepository;
    private final BigDecimal taxRate;
    private final BigDecimal deliveryCharge;

    public PricingService(CouponRepository couponRepository,
                          @Value("${bookworm.tax-rate}") BigDecimal taxRate,
                          @Value("${bookworm.delivery-charge}") BigDecimal deliveryCharge) {
        this.couponRepository = couponRepository;
        this.taxRate = taxRate;
        this.deliveryCharge = deliveryCharge.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * @param availableGiftPoints points the user wants to redeem (1 point = Rs. 1), 0 for none
     */
    public PriceBreakdown price(int itemCount, BigDecimal subtotal, String couponCode, int availableGiftPoints) {
        BigDecimal tax = subtotal.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal delivery = itemCount == 0 ? BigDecimal.ZERO.setScale(2) : deliveryCharge;
        BigDecimal gross = subtotal.add(tax).add(delivery);

        String appliedCode = null;
        BigDecimal couponDiscount = BigDecimal.ZERO.setScale(2);
        if (couponCode != null && itemCount > 0) {
            Coupon coupon = couponRepository.findByCodeIgnoreCaseAndActiveTrue(couponCode).orElse(null);
            if (coupon != null) {
                appliedCode = coupon.getCode();
                couponDiscount = coupon.getDiscountAmount().min(gross).setScale(2, RoundingMode.HALF_UP);
            }
        }

        BigDecimal afterCoupon = gross.subtract(couponDiscount);
        int points = Math.max(0, Math.min(availableGiftPoints, afterCoupon.intValue()));
        BigDecimal giftDiscount = BigDecimal.valueOf(points).setScale(2);

        return PriceBreakdown.builder()
                .itemCount(itemCount)
                .subtotal(subtotal.setScale(2, RoundingMode.HALF_UP))
                .tax(tax)
                .deliveryCharges(delivery)
                .couponCode(appliedCode)
                .couponDiscount(couponDiscount)
                .giftPointsDiscount(giftDiscount)
                .totalAmount(afterCoupon.subtract(giftDiscount))
                .build();
    }
}
