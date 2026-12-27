package com.rentHub.payment.gateway;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentHub.shared.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * eSewa ePay v2. The browser posts a signed form to eSewa, eSewa redirects back with a signed result, and the
 * server then asks eSewa's status API directly. Only that last answer marks a payment as paid.
 */
@Slf4j
@Component
public class EsewaGateway {

    private static final String SIGNED_FIELDS = "total_amount,transaction_uuid,product_code";
    private static final TypeReference<Map<String, Object>> JSON_MAP = new TypeReference<>() {};

    public enum Outcome { PAID, FAILED, PENDING }

    public record StatusResult(Outcome outcome, String referenceId) {}

    private final ObjectMapper objectMapper;
    private final RestClient http;
    private final boolean enabled;
    private final String productCode;
    private final String secretKey;
    private final String formUrl;
    private final String statusUrl;

    public EsewaGateway(ObjectMapper objectMapper,
                        @Value("${app.esewa.enabled}") boolean enabled,
                        @Value("${app.esewa.product-code}") String productCode,
                        @Value("${app.esewa.secret-key}") String secretKey,
                        @Value("${app.esewa.form-url}") String formUrl,
                        @Value("${app.esewa.status-url}") String statusUrl) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.productCode = productCode;
        this.secretKey = secretKey;
        this.formUrl = formUrl;
        this.statusUrl = statusUrl;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    public String formUrl() {
        if (!enabled) {
            throw new BadRequestException("eSewa payments are not available at the moment");
        }
        return formUrl;
    }

    public Map<String, String> buildForm(BigDecimal amount, String transactionId, String successUrl, String failureUrl) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("amount", format(amount));
        fields.put("tax_amount", "0");
        fields.put("total_amount", format(amount));
        fields.put("transaction_uuid", transactionId);
        fields.put("product_code", productCode);
        fields.put("product_service_charge", "0");
        fields.put("product_delivery_charge", "0");
        fields.put("success_url", successUrl);
        fields.put("failure_url", failureUrl);
        fields.put("signed_field_names", SIGNED_FIELDS);
        fields.put("signature", sign(SIGNED_FIELDS, fields));
        return fields;
    }

    /** Checks the signature on the redirect payload and returns its transaction id. */
    public String readTransactionId(String base64Data) {
        Map<String, String> fields;
        try {
            // Some browsers turn '+' into a space when they decode the query string
            byte[] json = Base64.getDecoder().decode(base64Data.trim().replace(' ', '+'));
            fields = objectMapper.readValue(json, JSON_MAP).entrySet().stream()
                    .filter(e -> e.getValue() != null)
                    .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().toString()));
        } catch (IllegalArgumentException | IOException ex) {
            throw new BadRequestException("The payment response could not be read");
        }
        String names = fields.getOrDefault("signed_field_names", "");
        String signature = fields.getOrDefault("signature", "");
        boolean coversTransaction = Arrays.asList(names.split(",")).contains("transaction_uuid");
        if (!coversTransaction || !MessageDigest.isEqual(
                sign(names, fields).getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8))) {
            throw new BadRequestException("The payment response is not genuine");
        }
        return fields.get("transaction_uuid");
    }

    /** Asks eSewa what happened. Empty when eSewa could not be reached. */
    public Optional<StatusResult> checkStatus(String transactionId, BigDecimal amount) {
        var uri = UriComponentsBuilder.fromUriString(statusUrl)
                .queryParam("product_code", productCode)
                .queryParam("total_amount", format(amount))
                .queryParam("transaction_uuid", transactionId)
                .encode().build().toUri();
        Map<String, Object> body;
        try {
            body = objectMapper.readValue(http.get().uri(uri).retrieve().body(String.class), JSON_MAP);
        } catch (RestClientException | IOException | IllegalArgumentException ex) {
            log.warn("eSewa status check failed for {}: {}", transactionId, ex.getMessage());
            return Optional.empty();
        }
        String status = String.valueOf(body.get("status"));
        String reference = body.get("ref_id") != null ? body.get("ref_id").toString() : null;
        return Optional.of(switch (status) {
            case "COMPLETE" -> new StatusResult(
                    matches(body, transactionId, amount) ? Outcome.PAID : Outcome.PENDING, reference);
            case "CANCELED", "NOT_FOUND", "FULL_REFUND" -> new StatusResult(Outcome.FAILED, reference);
            default -> new StatusResult(Outcome.PENDING, reference); // PENDING, AMBIGUOUS, PARTIAL_REFUND
        });
    }

    private boolean matches(Map<String, Object> body, String transactionId, BigDecimal amount) {
        try {
            boolean same = transactionId.equals(String.valueOf(body.get("transaction_uuid")))
                    && new BigDecimal(String.valueOf(body.get("total_amount")).replace(",", "")).compareTo(amount) == 0;
            if (!same) {
                log.error("eSewa returned a different transaction or amount for {}", transactionId);
            }
            return same;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    String sign(String fieldNames, Map<String, String> fields) {
        String message = Arrays.stream(fieldNames.split(","))
                .map(name -> name + "=" + fields.getOrDefault(name, ""))
                .collect(Collectors.joining(","));
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getEncoder().encodeToString(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String format(BigDecimal amount) {
        return amount.stripTrailingZeros().toPlainString();
    }
}
