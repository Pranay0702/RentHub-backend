package com.rentHub.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentHub.payment.gateway.EsewaGateway;
import com.rentHub.payment.gateway.PaymentGateway.Order;
import com.rentHub.payment.gateway.PaymentGateway.Outcome;
import com.rentHub.shared.exception.BadRequestException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EsewaGatewayTest {

    private static final String KEY = "test-key";
    private HttpServer server;
    private volatile String reply = "{}";
    private EsewaGateway gateway;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/status", ex -> {
            byte[] body = reply.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
        gateway = new EsewaGateway(new ObjectMapper(), true, "EPAYTEST", KEY, "http://form",
                "http://127.0.0.1:" + server.getAddress().getPort() + "/status");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static Order order(BigDecimal amount) {
        return new Order(UUID.randomUUID(), "RH-1", null, amount, "Rent");
    }

    private static String hmac(String message) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(KEY.getBytes(), "HmacSHA256"));
        return Base64.getEncoder().encodeToString(mac.doFinal(message.getBytes()));
    }

    private static String encode(String json) {
        return Base64.getEncoder().encodeToString(json.getBytes());
    }

    @Test
    void form_signsAmountTransactionAndProductInOrder() throws Exception {
        var form = gateway.buildForm(new BigDecimal("6500.00"), "RH-1", "http://ok", "http://no");
        assertEquals("6500", form.get("total_amount"));
        assertEquals(hmac("total_amount=6500,transaction_uuid=RH-1,product_code=EPAYTEST"), form.get("signature"));
    }

    @Test
    void redirect_validSignature_returnsTransaction() throws Exception {
        String sig = hmac("status=COMPLETE,transaction_uuid=RH-1,"
                + "signed_field_names=status,transaction_uuid,signed_field_names");
        assertEquals("RH-1", gateway.readTransactionId(encode("""
                {"status":"COMPLETE","transaction_uuid":"RH-1",
                 "signed_field_names":"status,transaction_uuid,signed_field_names","signature":"%s"}""".formatted(sig))));
    }

    @Test
    void redirect_tamperedOrGarbage_isRejected() {
        assertThrows(BadRequestException.class, () -> gateway.readTransactionId(encode(
                "{\"transaction_uuid\":\"RH-1\",\"signed_field_names\":\"transaction_uuid\",\"signature\":\"x\"}")));
        assertThrows(BadRequestException.class, () -> gateway.readTransactionId("%%%"));
        assertThrows(BadRequestException.class, () -> gateway.readTransactionId(encode("{}")));
    }

    @ParameterizedTest
    @CsvSource({"COMPLETE,PAID", "PENDING,PENDING", "AMBIGUOUS,PENDING", "NOT_FOUND,FAILED", "CANCELED,FAILED"})
    void status_isMapped(String status, Outcome expected) {
        reply = "{\"status\":\"" + status + "\",\"transaction_uuid\":\"RH-1\",\"total_amount\":\"1,000.0\",\"ref_id\":\"A1\"}";
        assertEquals(expected, gateway.checkStatus(order(new BigDecimal("1000.00"))).orElseThrow());
    }

    @Test
    void status_differentAmount_isNeverPaid() {
        reply = "{\"status\":\"COMPLETE\",\"transaction_uuid\":\"RH-1\",\"total_amount\":10.0}";
        assertEquals(Outcome.PENDING, gateway.checkStatus(order(new BigDecimal("1000"))).orElseThrow());
    }

    @Test
    void status_unreachable_isUnknown() {
        server.stop(0);
        assertTrue(gateway.checkStatus(order(BigDecimal.TEN)).isEmpty());
    }
}
