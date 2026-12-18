package com.example.adaptivesaga.payment;

import com.example.adaptivesaga.payment.application.FailFirstAttempts;
import com.example.adaptivesaga.payment.application.PaymentCommandHandler;
import com.example.adaptivesaga.payment.application.PaymentRepository;
import com.example.adaptivesaga.payment.application.TransientFaults;
import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Payment simulation settings and, in the {@code fault} profile only, the T02 transient-fault hook. */
@Configuration
class PaymentConfiguration {

    @Bean
    PaymentCommandHandler paymentCommandHandler(
            PaymentRepository payments,
            TransientFaults faults,
            @Value("${payment.simulation.decline-above:10000.00}") BigDecimal declineAbove) {
        return new PaymentCommandHandler(payments, faults, declineAbove);
    }

    @Bean
    @Profile("!fault")
    TransientFaults noTransientFaults() {
        return TransientFaults.NONE;
    }

    @Bean
    @Profile("fault")
    TransientFaults failFirstAttempts(
            @Value("${fault.payment.transient-customer-prefix:fault-transient-}") String prefix,
            @Value("${fault.payment.transient-failures:2}") int failures) {
        return new FailFirstAttempts(prefix, failures);
    }
}
