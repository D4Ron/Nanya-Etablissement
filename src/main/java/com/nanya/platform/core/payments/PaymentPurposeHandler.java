package com.nanya.platform.core.payments;

/** Credits what was paid for (an invoice, an order). Called once per approved payment. */
public interface PaymentPurposeHandler {
    String purpose();

    void approved(OnlinePayment payment);
}
