package com.example.adaptivesaga.payment.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.command.AuthorizePaymentCommand;
import com.example.adaptivesaga.contracts.command.RefundPaymentCommand;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import com.example.adaptivesaga.contracts.event.PaymentAuthorized;
import com.example.adaptivesaga.contracts.event.PaymentDeclined;
import com.example.adaptivesaga.contracts.event.PaymentRefunded;
import com.example.adaptivesaga.payment.domain.Payment;
import com.example.adaptivesaga.payment.domain.PaymentStatus;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/** Simulated authorise and refund (LLD step table, ADR-0007 §7–8). Built by {@code PaymentConfiguration}. */
public class PaymentCommandHandler implements CommandHandler {

    private final PaymentRepository payments;
    private final TransientFaults faults;
    private final BigDecimal declineAbove;

    public PaymentCommandHandler(PaymentRepository payments, TransientFaults faults, BigDecimal declineAbove) {
        this.payments = payments;
        this.faults = faults;
        this.declineAbove = declineAbove;
    }

    @Override
    public CommandResult handle(MessageEnvelope command) {
        if (faults.shouldFail(command)) {
            return new CommandResult.Failed(
                    new OperationFailed("SIMULATED_TRANSIENT", "fault profile: simulated transient failure", true));
        }
        return switch (command.payload()) {
            case AuthorizePaymentCommand c -> authorize(c);
            case RefundPaymentCommand c -> refund(c.orderId());
            default -> throw new IllegalArgumentException("payment-service does not handle " + command.type());
        };
    }

    private CommandResult authorize(AuthorizePaymentCommand c) {
        if (payments.findByOrder(c.orderId()).isPresent()) {
            return new CommandResult.Rejected(new PaymentDeclined(c.orderId(), "PAYMENT_EXISTS"));
        }
        Payment payment = Payment.authorize(UUID.randomUUID(), c.orderId(), c.customerId(), c.amount(), declineAbove);
        payments.insert(payment);
        if (payment.status() == PaymentStatus.DECLINED) {
            return new CommandResult.Rejected(new PaymentDeclined(c.orderId(), "LIMIT_EXCEEDED"));
        }
        return new CommandResult.Committed(new PaymentAuthorized(c.orderId(), payment.paymentId()));
    }

    private CommandResult refund(UUID orderId) {
        Optional<Payment> found = payments.findByOrder(orderId);
        if (found.isEmpty() || !found.get().isRefundable()) {
            return new CommandResult.Failed(
                    new OperationFailed("PAYMENT_NOT_REFUNDABLE", "no authorised payment for order " + orderId, false));
        }
        Payment payment = found.get();
        payment.refund();
        payments.updateStatus(payment);
        return new CommandResult.Committed(new PaymentRefunded(orderId, payment.paymentId()));
    }
}
