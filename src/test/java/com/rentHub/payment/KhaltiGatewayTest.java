package com.rentHub.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentHub.payment.gateway.KhaltiGateway;
import com.rentHub.payment.gateway.PaymentGateway.Order;
import com.rentHub.payment.gateway.PaymentGateway.Outcome;
import com.rentHub.shared.exception.BadRequestException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Runs against a small local server that answers the way Khalti's documentation describes. */
class KhaltiGatewayTest {

    private final ObjectMapper json = new ObjectMapper();
    private HttpServer server;
    private volatile int code = 200;
    private volatile String reply = "{}";
    private volatile String path;
    private volatile String authorization;
    private volatile JsonNode sent;
    private KhaltiGateway gateway;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", ex -> {
            path = ex.getRequestURI().getPath();
            authorization = ex.getRequestHeaders().getFirst("Authorization");
            sent = json.readTree(ex.getRequestBody());
            byte[] body = reply.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "application/json");
            ex.sendResponseHeaders(code, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
        gateway = new KhaltiGateway(json, "secret",
                "http://127.0.0.1:" + server.getAddress().getPort() + "/api/v2/", "http://site");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static Order order(String amount, String pidx) {
        return new Order(UUID.randomUUID(), "RH-1", pidx, new BigDecimal(amount), "Rent for month 1");
    }

    @Test
    void start_sendsPaisaAndReturnsThePaymentPage() {
        reply = "{\"pidx\":\"P1\",\"payment_url\":\"https://test-pay.khalti.com/?pidx=P1\"}";
        var checkout = gateway.start(order("6500.50", null), "http://site/payment/khalti");
        assertEquals("/api/v2/epayment/initiate/", path);
        assertEquals("Key secret", authorization);
        assertEquals(650050, sent.get("amount").asLong());
        assertEquals("RH-1", sent.get("purchase_order_id").asText());
        assertEquals("http://site/payment/khalti", sent.get("return_url").asText());
        assertEquals("P1", checkout.gatewayReference());
        assertEquals("https://test-pay.khalti.com/?pidx=P1", checkout.url());
        assertNull(checkout.formFields());
    }

    @Test
    void start_refusedOrTooSmall_isReported() {
        code = 401;
        reply = "{\"detail\":\"Invalid token.\"}";
        assertThrows(BadRequestException.class, () -> gateway.start(order("6500", null), "http://site"));
        assertThrows(BadRequestException.class, () -> gateway.start(order("9.99", null), "http://site"));
    }

    @ParameterizedTest
    @CsvSource({"200,Completed,PAID", "200,Pending,PENDING", "200,Initiated,PENDING", "200,Refunded,FAILED",
            "400,Expired,FAILED", "400,User canceled,FAILED"})
    void status_isMapped(int httpCode, String status, Outcome expected) {
        code = httpCode;
        reply = "{\"pidx\":\"P1\",\"total_amount\":650000,\"status\":\"" + status + "\"}";
        assertEquals(expected, gateway.checkStatus(order("6500", "P1")).orElseThrow());
        assertEquals("P1", sent.get("pidx").asText());
    }

    @Test
    void status_differentAmountOrPayment_isNeverPaid() {
        reply = "{\"pidx\":\"P1\",\"total_amount\":1000,\"status\":\"Completed\"}";
        assertEquals(Outcome.PENDING, gateway.checkStatus(order("6500", "P1")).orElseThrow());
        assertEquals(Outcome.PENDING, gateway.checkStatus(order("10", "P2")).orElseThrow());
    }

    @Test
    void status_wrongKeyOrUnreachable_isUnknown() {
        code = 401;
        reply = "{\"detail\":\"Invalid token.\"}";
        assertTrue(gateway.checkStatus(order("6500", "P1")).isEmpty());
        server.stop(0);
        assertTrue(gateway.checkStatus(order("6500", "P1")).isEmpty());
    }

    @Test
    void status_neverRegisteredWithKhalti_isFailed() {
        assertEquals(Outcome.FAILED, gateway.checkStatus(order("6500", null)).orElseThrow());
    }

    @Test
    void withoutAKey_itIsSwitchedOff() {
        assertTrue(gateway.isEnabled());
        assertTrue(gateway.isTestMode());
        assertFalse(new KhaltiGateway(json, "", "https://khalti.com/api/v2", "http://site").isEnabled());
        assertFalse(new KhaltiGateway(json, "k", "https://khalti.com/api/v2", "http://site").isTestMode());
    }
}
