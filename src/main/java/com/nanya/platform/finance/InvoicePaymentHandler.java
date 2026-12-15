package com.nanya.platform.finance;

import com.nanya.platform.core.payments.OnlinePayment;
import com.nanya.platform.core.payments.PaymentPurposeHandler;
import com.nanya.platform.core.tenancy.Tenants;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** An approved online payment for a school invoice becomes a receipt in that establishment. */
@Component
@RequiredArgsConstructor
public class InvoicePaymentHandler implements PaymentPurposeHandler {

    public static final String PURPOSE = "INVOICE";

    private final Tenants tenants;
    private final FinanceRepos.Invoices invoices;
    private final BillingService billing;

    @Override
    public String purpose() {
        return PURPOSE;
    }

    @Override
    public void approved(OnlinePayment payment) {
        tenants.inside(tenants.byId(payment.getEstablishmentId()), () -> {
            Invoice invoice = invoices.findById(payment.getPurposeId()).orElseThrow();
            var amount = payment.getAmount().min(invoice.balance());
            return amount.signum() > 0 ? billing.record(invoice, amount, PaymentMethod.ONLINE, payment.getProviderReference(), null, null) : null;
        });
    }
}
