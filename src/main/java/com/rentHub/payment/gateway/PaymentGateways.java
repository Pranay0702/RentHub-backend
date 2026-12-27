package com.rentHub.payment.gateway;

import com.rentHub.payment.entity.Payment;
import com.rentHub.payment.entity.PaymentMethod;
import com.rentHub.shared.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/** Every online payment provider the server knows. */
@Component
public class PaymentGateways {

    private final List<PaymentGateway> gateways;

    public PaymentGateways(List<PaymentGateway> gateways) {
        this.gateways = gateways.stream().sorted(Comparator.comparing(PaymentGateway::method)).toList();
    }

    public List<PaymentGateway> enabled() {
        return gateways.stream().filter(PaymentGateway::isEnabled).toList();
    }

    /** The provider for a new payment. */
    public PaymentGateway requireEnabled(PaymentMethod method) {
        return enabled().stream().filter(g -> g.method() == method).findFirst()
                .orElseThrow(() -> new BadRequestException(
                        method.getLabel() + " payments are not available at the moment"));
    }

    /** The provider an existing payment was started with, even if it has been switched off since. */
    public PaymentGateway of(Payment payment) {
        return gateways.stream().filter(g -> g.method().is(payment)).findFirst()
                .orElseThrow(() -> new BadRequestException("This is not an online payment"));
    }

    public boolean handles(Payment payment) {
        return gateways.stream().anyMatch(g -> g.method().is(payment));
    }

    public List<String> methodNames() {
        return gateways.stream().map(g -> g.method().name()).toList();
    }
}
