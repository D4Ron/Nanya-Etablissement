<?php

namespace App\Services\Billing\MobileMoney;

use App\Models\OnlinePayment;
use Illuminate\Support\Facades\Http;
use RuntimeException;

/**
 * FedaPay (T-Money and Moov Money in Togo, XOF). Set FEDAPAY_SECRET_KEY,
 * FEDAPAY_WEBHOOK_SECRET and FEDAPAY_ENVIRONMENT (sandbox, then live) in .env,
 * and point the FedaPay webhook to /paiement-en-ligne/webhook/fedapay.
 */
class FedaPayProvider implements MobileMoneyProvider
{
    public function __construct(private array $config) {}

    public function name(): string
    {
        return 'fedapay';
    }

    public function supports(string $currencyCode): bool
    {
        return filled($this->config['secret_key'] ?? null) && in_array($currencyCode, $this->config['currencies'] ?? ['XOF'], true);
    }

    public function start(OnlinePayment $payment, string $returnUrl): string
    {
        $invoice = $payment->invoice;
        $student = $invoice->student;
        $user = $payment->user;
        [$first, $last] = array_pad(explode(' ', (string) $user?->name, 2), 2, '');

        $created = $this->api()->post('transactions', [
            'description' => "Scolarité {$student->full_name} — facture {$invoice->number}",
            'amount' => (int) round($payment->amount),
            'currency' => ['iso' => $invoice->establishment->country->currency_code],
            'callback_url' => $returnUrl,
            'customer' => array_filter([
                'firstname' => $first ?: 'Parent', 'lastname' => $last ?: $student->last_name,
                'email' => $user?->email && ! str_ends_with($user->email, '.invalid') ? $user->email : null,
                'phone_number' => $payment->phone ? ['number' => $payment->phone, 'country' => strtolower($invoice->establishment->country->code)] : null,
            ]),
            'custom_metadata' => ['online_payment_id' => $payment->id],
        ]);
        $transaction = $this->transaction($created);
        $payment->forceFill(['provider_reference' => (string) $transaction['id']])->save();

        $token = $this->api()->post("transactions/{$transaction['id']}/token");
        $this->check($token);

        return (string) $token->json('url');
    }

    public function status(string $reference): string
    {
        $status = $this->transaction($this->api()->get('transactions/'.rawurlencode($reference)))['status'] ?? 'pending';

        return match ($status) {
            'approved', 'transferred' => 'approved',
            'declined' => 'declined',
            'canceled', 'refunded' => 'canceled',
            'pending' => 'pending',
            default => 'failed',
        };
    }

    /** Header "X-FEDAPAY-SIGNATURE: t=<time>,s=<hmac-sha256 of "<time>.<payload>">". */
    public function webhookReference(string $payload, array $headers): ?string
    {
        $secret = $this->config['webhook_secret'] ?? null;
        $header = $headers['x-fedapay-signature'][0] ?? $headers['x-fedapay-signature'] ?? null;

        if (! $secret || ! is_string($header)) {
            return null;
        }

        parse_str(str_replace(',', '&', $header), $parts);
        $time = $parts['t'] ?? null;
        $signature = $parts['s'] ?? null;

        if (! $time || ! $signature || abs(time() - (int) $time) > 600) {
            return null;
        }

        if (! hash_equals(hash_hmac('sha256', $time.'.'.$payload, $secret), $signature)) {
            return null;
        }

        $id = data_get(json_decode($payload, true), 'entity.id');

        return $id !== null ? (string) $id : null;
    }

    private function api(): \Illuminate\Http\Client\PendingRequest
    {
        $base = ($this->config['environment'] ?? 'sandbox') === 'live' ? 'https://api.fedapay.com/v1/' : 'https://sandbox-api.fedapay.com/v1/';

        return Http::baseUrl($base)->timeout(20)->acceptJson()->withToken($this->config['secret_key']);
    }

    private function transaction(\Illuminate\Http\Client\Response $response): array
    {
        $this->check($response);
        $data = $response->json('v1/transaction') ?? $response->json('transaction') ?? $response->json();

        if (! isset($data['id'])) {
            throw new RuntimeException('Réponse FedaPay inattendue.');
        }

        return $data;
    }

    private function check(\Illuminate\Http\Client\Response $response): void
    {
        if ($response->failed()) {
            throw new RuntimeException('FedaPay a refusé la demande (HTTP '.$response->status().').');
        }
    }
}
