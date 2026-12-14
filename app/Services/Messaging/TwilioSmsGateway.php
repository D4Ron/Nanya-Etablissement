<?php

namespace App\Services\Messaging;

use Illuminate\Support\Facades\Http;

/** Twilio, for numbers a local aggregator does not reach. SMS_DRIVER=twilio. */
class TwilioSmsGateway implements SmsGateway
{
    public function __construct(private array $config) {}

    public function send(string $to, string $message): ?string
    {
        try {
            $response = Http::timeout(15)
                ->withBasicAuth($this->config['sid'], $this->config['token'])
                ->asForm()
                ->post("https://api.twilio.com/2010-04-01/Accounts/{$this->config['sid']}/Messages.json", [
                    'To' => $to, 'From' => $this->config['from'], 'Body' => $message,
                ]);
        } catch (\Illuminate\Http\Client\ConnectionException) {
            throw new SmsFailed('Twilio injoignable.');
        }

        if ($response->failed()) {
            throw new SmsFailed('Refusé par Twilio : '.($response->json('message') ?? 'HTTP '.$response->status()), permanent: $response->status() === 400);
        }

        return $response->json('sid');
    }
}
