<?php

namespace App\Services\Messaging;

use Illuminate\Support\Facades\Http;

/**
 * Any SMS aggregator with an HTTP API (the usual case in Togo and Burundi):
 * the URL, the token and the names of the fields are set in .env, so a new
 * provider needs no code. Example for a JSON API:
 *
 *   SMS_DRIVER=http
 *   SMS_HTTP_URL=https://api.fournisseur.example/v1/sms
 *   SMS_HTTP_TOKEN=…                       (sent as "Authorization: Bearer …")
 *   SMS_HTTP_FIELDS=to:to,message:text,sender:from
 *   SMS_HTTP_ID_PATH=data.id              (where the message id is in the reply)
 */
class HttpSmsGateway implements SmsGateway
{
    public function __construct(private array $config) {}

    public function send(string $to, string $message): ?string
    {
        $fields = $this->fields();
        $number = ($this->config['plus'] ?? true) ? $to : ltrim($to, '+');
        $payload = array_filter([
            $fields['to'] => $number,
            $fields['message'] => $message,
            $fields['sender'] ?? null => $this->config['sender'] ?? null,
        ], fn ($v, $k) => $k !== '' && $v !== null, ARRAY_FILTER_USE_BOTH);

        $request = Http::timeout(15)->acceptJson();
        if (filled($this->config['token'] ?? null)) {
            $request = $request->withToken($this->config['token']);
        }

        try {
            $response = ($this->config['format'] ?? 'json') === 'form'
                ? $request->asForm()->post($this->config['url'], $payload)
                : $request->post($this->config['url'], $payload);
        } catch (\Illuminate\Http\Client\ConnectionException $e) {
            throw new SmsFailed('Fournisseur SMS injoignable.');
        }

        if ($response->failed()) {
            throw new SmsFailed('Refusé par le fournisseur (HTTP '.$response->status().')', permanent: $response->clientError() && $response->status() !== 429);
        }

        $path = $this->config['id_path'] ?? null;

        return $path ? (string) data_get($response->json(), $path) ?: null : null;
    }

    /** "to:to,message:text,sender:from" → ['to' => 'to', 'message' => 'text', 'sender' => 'from'] */
    private function fields(): array
    {
        $map = ['to' => 'to', 'message' => 'message', 'sender' => 'sender'];
        foreach (array_filter(explode(',', (string) ($this->config['fields'] ?? ''))) as $pair) {
            [$ours, $theirs] = array_pad(explode(':', $pair, 2), 2, '');
            $map[trim($ours)] = trim($theirs);
        }

        return $map;
    }
}
