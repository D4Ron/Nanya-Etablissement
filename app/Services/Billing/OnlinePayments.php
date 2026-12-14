<?php

namespace App\Services\Billing;

use App\Enums\PaymentMethod;
use App\Models\Invoice;
use App\Models\OnlinePayment;
use App\Models\User;
use App\Services\Billing\MobileMoney\MobileMoneyProvider;
use App\Support\Phone;
use App\Support\Tenancy\TenantContext;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Log;
use Illuminate\Validation\ValidationException;

/**
 * Families paying online. start() sends them to the provider; settle() books
 * the payment once the provider confirms it. settle() is safe to call any
 * number of times (return page, webhook, retry): a transaction is booked once.
 */
class OnlinePayments
{
    public function __construct(private MobileMoneyProvider $provider, private BillingService $billing, private TenantContext $tenant) {}

    public function availableFor(Invoice $invoice): bool
    {
        return $invoice->balance > 0 && $this->provider->supports($invoice->establishment->country->currency_code);
    }

    public function start(Invoice $invoice, User $user, float $amount, ?string $phone): string
    {
        return $this->tenant->run($invoice->establishment, function () use ($invoice, $user, $amount, $phone) {
            $amount = round($amount);
            if ($amount < 100 || $amount > $invoice->balance + 0.001) {
                throw ValidationException::withMessages(['amount' => 'Montant entre 100 et '.$this->billing->format($invoice, $invoice->balance).'.']);
            }

            $payment = OnlinePayment::create([
                'invoice_id' => $invoice->id, 'user_id' => $user->id, 'provider' => $this->provider->name(),
                'amount' => $amount, 'phone' => Phone::normalize($phone, $invoice->establishment->country),
            ]);

            return $this->provider->start($payment, route('online-payment.return', $payment));
        });
    }

    public function settle(OnlinePayment $online): OnlinePayment
    {
        if (! $online->provider_reference || in_array($online->status, ['approved', 'review'], true)) {
            return $online;
        }

        $status = $this->provider->status($online->provider_reference);

        return $this->tenant->run($online->invoice->establishment, function () use ($online, $status) {
            return DB::transaction(function () use ($online, $status) {
                $locked = OnlinePayment::whereKey($online->id)->lockForUpdate()->first();

                if (in_array($locked->status, ['approved', 'review'], true)) {
                    return $locked;
                }

                if ($status !== 'approved') {
                    $locked->update(['status' => $status]);

                    return $locked;
                }

                try {
                    $payment = $this->billing->recordPayment(
                        $locked->invoice, $locked->amount, PaymentMethod::MobileMoney,
                        'FedaPay '.$locked->provider_reference, $locked->user?->name,
                    );
                    $locked->update(['status' => 'approved', 'payment_id' => $payment->id]);
                } catch (ValidationException $e) {
                    // Paid at the provider but no longer owed (paid at the cashier meanwhile): accounting decides.
                    $locked->update(['status' => 'review']);
                    Log::warning('Paiement en ligne à vérifier', ['online_payment' => $locked->id, 'reason' => $e->getMessage()]);
                }

                return $locked;
            });
        });
    }
}
