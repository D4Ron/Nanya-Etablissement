<?php

namespace App\Services\Billing\MobileMoney;

use App\Models\Invoice;

/**
 * Contract for an online payment provider (FedaPay, PayDunya, CinetPay in
 * Togo; Lumicash/EcoCash in Burundi). Not wired yet: it needs the company
 * KYC with the provider. Until then, Mobile Money payments are recorded by
 * the cashier with the transaction reference.
 */
interface MobileMoneyProvider
{
    /** Starts a payment and returns the URL or USSD instructions to show the parent. */
    public function initiate(Invoice $invoice, float $amount, string $phone): string;

    /** Confirms a provider callback; returns the transaction reference when it is genuine and paid. */
    public function verify(array $callbackPayload): ?string;
}
