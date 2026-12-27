package com.rentHub.payment.entity;

import com.rentHub.shared.exception.BadRequestException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Locale;

@Getter
@RequiredArgsConstructor
public enum PaymentMethod {
    CASH("cash"),
    ESEWA("eSewa"),
    KHALTI("Khalti");

    private final String label;

    /** Stored in the database and sent by the web client as its name. */
    public boolean is(Payment payment) {
        return name().equals(payment.getPaymentMethod());
    }

    public static PaymentMethod parse(String value) {
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Choose cash, eSewa or Khalti");
        }
    }
}
