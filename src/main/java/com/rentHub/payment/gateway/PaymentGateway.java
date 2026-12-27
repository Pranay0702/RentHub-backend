package com.rentHub.payment.gateway;

import com.rentHub.payment.entity.PaymentMethod;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * An online payment provider. To support another one, add it to {@link PaymentMethod} and implement this
 * interface: the payment service finds it by its method.
 */
public interface PaymentGateway {

    enum Outcome { PAID, FAILED, PENDING }

    /**
     * What is being paid.
     *
     * @param reference        our own id for this attempt
     * @param gatewayReference the provider's id, or null when it has not given one
     */
    record Order(UUID paymentId, String reference, String gatewayReference, BigDecimal amount, String description) {}

    /**
     * Where to send the browser.
     *
     * @param formFields       posted to the address as a form, or null for a normal link
     * @param gatewayReference the provider's id for this attempt, or null when it uses ours
     */
    record Checkout(String url, Map<String, String> formFields, String gatewayReference) {}

    PaymentMethod method();

    boolean isEnabled();

    /** True while connected to the provider's sandbox, where no real money is moved. */
    boolean isTestMode();

    /**
     * Prepares a payment. May call the provider, so never call it inside a transaction.
     *
     * @param returnUrl address of the page in our web client that the provider sends the browser back to
     */
    Checkout start(Order order, String returnUrl);

    /** Asks the provider what happened. Empty when it could not be reached. */
    Optional<Outcome> checkStatus(Order order);
}
