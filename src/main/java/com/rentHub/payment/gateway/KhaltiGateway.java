package com.rentHub.payment.gateway;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentHub.payment.entity.PaymentMethod;
import com.rentHub.shared.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Khalti ePayment (KPG-2). Our server registers the payment and gets a "pidx" and a payment page. After paying,
 * Khalti sends the browser back, and only the lookup API decides whether the payment went through.
 */
@Slf4j
@Component
public class KhaltiGateway implements PaymentGateway {

    private static final TypeReference<Map<String, Object>> JSON_MAP = new TypeReference<>() {};
    private static final BigDecimal MINIMUM = BigDecimal.TEN;

    private final ObjectMapper objectMapper;
    private final RestClient http = GatewayHttp.create();
    private final String secretKey;
    private final String baseUrl;
    private final String websiteUrl;

    public KhaltiGateway(ObjectMapper objectMapper,
                         @Value("${app.khalti.secret-key}") String secretKey,
                         @Value("${app.khalti.base-url}") String baseUrl,
                         @Value("${app.frontend.url}") String websiteUrl) {
        this.objectMapper = objectMapper;
        this.secretKey = secretKey.trim();
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.websiteUrl = websiteUrl;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.KHALTI;
    }

    @Override
    public boolean isEnabled() {
        return !secretKey.isEmpty();
    }

    @Override
    public boolean isTestMode() {
        return !baseUrl.startsWith("https://khalti.com/");
    }

    @Override
    public Checkout start(Order order, String returnUrl) {
        if (order.amount().compareTo(MINIMUM) < 0) {
            throw new BadRequestException("Khalti accepts payments of Rs. 10 or more");
        }
        Map<String, Object> answer = post("/epayment/initiate/", Map.of(
                "return_url", returnUrl,
                "website_url", websiteUrl,
                "amount", toPaisa(order.amount()),
                "purchase_order_id", order.reference(),
                "purchase_order_name", order.description()))
                .orElseThrow(() -> new BadRequestException("Khalti is not answering. Please try again in a moment."));
        if (!(answer.get("pidx") instanceof String pidx) || !(answer.get("payment_url") instanceof String url)) {
            log.error("Khalti refused payment {}: {}", order.reference(), answer);
            throw new BadRequestException("Khalti could not start this payment. Please choose another method.");
        }
        return new Checkout(url, null, pidx);
    }

    @Override
    public Optional<Outcome> checkStatus(Order order) {
        if (order.gatewayReference() == null) {
            return Optional.of(Outcome.FAILED); // never reached Khalti, so it cannot have been paid
        }
        return post("/epayment/lookup/", Map.of("pidx", order.gatewayReference()))
                .filter(answer -> answer.get("status") != null) // e.g. a wrong key: says nothing about the payment
                .map(answer -> switch (answer.get("status").toString()) {
                    case "Completed" -> matches(answer, order) ? Outcome.PAID : Outcome.PENDING;
                    case "Expired", "User canceled", "Refunded" -> Outcome.FAILED;
                    default -> Outcome.PENDING; // Pending, Initiated, Partially Refunded
                });
    }

    /** Khalti also answers with 400 for expired and cancelled payments, so the body is read whatever the status. */
    private Optional<Map<String, Object>> post(String path, Map<String, Object> body) {
        try {
            String json = http.post().uri(baseUrl + path)
                    .header("Authorization", "Key " + secretKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(body))
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> { })
                    .body(String.class);
            return json == null ? Optional.empty() : Optional.of(objectMapper.readValue(json, JSON_MAP));
        } catch (RestClientException | IOException ex) {
            log.warn("Khalti request {} failed: {}", path, ex.getMessage());
            return Optional.empty();
        }
    }

    private static boolean matches(Map<String, Object> answer, Order order) {
        boolean same = order.gatewayReference().equals(answer.get("pidx"))
                && String.valueOf(toPaisa(order.amount())).equals(String.valueOf(answer.get("total_amount")));
        if (!same) {
            log.error("Khalti returned a different payment or amount for {}", order.reference());
        }
        return same;
    }

    private static long toPaisa(BigDecimal rupees) {
        return rupees.movePointRight(2).longValueExact();
    }
}
