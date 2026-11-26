package com.oet.payment.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Published when a payment becomes VALID. Holds plain values (no entities) so it can be
 * handled asynchronously after the transaction commits.
 */
public record PurchaseCompletedEvent(
        String email,
        String firstName,
        String profession,
        String orderId,
        String packageName,
        LocalDateTime purchasedAt,
        LocalDateTime accessEndsAt,
        BigDecimal amount,
        String currency,
        String paymentMethod,
        String cardLast4
) {

    private static final int LAST_DIGITS = 4;

    /**
     * Returns the last four digits of a masked card number (e.g. "432149XXXXXX0667" -> "0667"),
     * or null when the value is missing or does not end in digits (e.g. mobile banking).
     */
    public static String cardLast4(String maskedCardNumber) {
        if (maskedCardNumber == null) {
            return null;
        }
        String trimmed = maskedCardNumber.trim();
        if (trimmed.length() < LAST_DIGITS) {
            return null;
        }
        String last = trimmed.substring(trimmed.length() - LAST_DIGITS);
        return last.matches("\\d{4}") ? last : null;
    }
}
