<?php

namespace App\Notifications;

use App\Models\Payment;

class PaymentReceived extends FamilyNotification
{
    public function __construct(public Payment $payment) {}

    protected function title(): string
    {
        return 'Paiement reçu';
    }

    protected function body(): string
    {
        $invoice = $this->payment->invoice;
        $money = fn (float $v) => $invoice->establishment->country->formatMoney($v);

        return "{$money($this->payment->amount)} pour {$invoice->student->first_name}, reçu {$this->payment->receipt_number}. Reste à payer : {$money($invoice->balance)}.";
    }
}
