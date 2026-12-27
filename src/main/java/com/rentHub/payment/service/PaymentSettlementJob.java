package com.rentHub.payment.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Finishes online payments when the student paid but closed the page before returning to RentHub. */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentSettlementJob {

    private final PaymentService paymentService;

    @Scheduled(initialDelay = 60_000, fixedDelay = 600_000)
    public void settleOpenPayments() {
        for (var id : paymentService.findUnsettled()) {
            try {
                paymentService.settle(id);
            } catch (RuntimeException ex) {
                log.warn("Payment {} could not be settled: {}", id, ex.getMessage()); // the others still get their turn
            }
        }
    }
}
