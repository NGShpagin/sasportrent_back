package ru.saschoolsport.order.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class OrderPriceCalculator {

    private OrderPriceCalculator() {
    }

    static BigDecimal lineAmount(BigDecimal pricePerHour, int quantity, BigDecimal hours) {
        if (pricePerHour == null) {
            throw new IllegalArgumentException("Model price is not set");
        }
        return pricePerHour.multiply(BigDecimal.valueOf(quantity)).multiply(hours)
                .setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal discountAmount(BigDecimal promoDiscount, BigDecimal fixedTotal) {
        if (promoDiscount == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal discount = promoDiscount.setScale(2, RoundingMode.HALF_UP);
        if (discount.signum() < 0 || discount.compareTo(fixedTotal) > 0) {
            throw new IllegalArgumentException("Promocode discount is invalid");
        }
        return discount;
    }

    static int wholeRubles(BigDecimal amount) {
        if (amount.signum() <= 0) {
            return 0;
        }
        return amount.setScale(0, RoundingMode.DOWN).intValueExact();
    }

    static BigDecimal amountToPay(BigDecimal fixedTotal, BigDecimal discount, int usedPoints) {
        if (usedPoints < 0) {
            throw new IllegalArgumentException("Used points are invalid");
        }
        BigDecimal amountToPay = fixedTotal
                .subtract(discount)
                .subtract(BigDecimal.valueOf(usedPoints))
                .setScale(2, RoundingMode.HALF_UP);
        if (amountToPay.signum() < 0) {
            throw new IllegalArgumentException("Amount to pay is negative");
        }
        return amountToPay;
    }
}
