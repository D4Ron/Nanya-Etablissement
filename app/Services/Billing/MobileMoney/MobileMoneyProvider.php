<?php

namespace App\Services\Billing\MobileMoney;

use App\Models\OnlinePayment;

/**
 * An online payment provider. The family is sent to the provider's page;
 * the payment is only booked once the provider's own API confirms it, never
 * on what the browser or a callback claims.
 */
interface MobileMoneyProvider
{
    public function name(): string;

    /** Whether the provider can take payments in this currency (XOF, BIF…). */
    public function supports(string $currencyCode): bool;

    /** Creates the transaction at the provider; returns the URL to send the family to. Sets provider_reference. */
    public function start(OnlinePayment $payment, string $returnUrl): string;

    /** Asks the provider for the transaction's status: pending, approved, declined, canceled or failed. */
    public function status(string $reference): string;

    /** Checks a webhook's signature; returns the provider reference it is about, or null when not genuine. */
    public function webhookReference(string $payload, array $headers): ?string;
}
