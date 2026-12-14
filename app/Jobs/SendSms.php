<?php

namespace App\Jobs;

use App\Models\SmsMessage;
use App\Services\Messaging\SmsFailed;
use App\Services\Messaging\SmsGateway;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Foundation\Queue\Queueable;

/** Sends one recorded SMS; retried with growing delays while the provider is unavailable. */
class SendSms implements ShouldQueue
{
    use Queueable;

    public int $tries = 5;

    public function __construct(public int $messageId) {}

    public function backoff(): array
    {
        return [60, 300, 900, 3600];
    }

    public function handle(SmsGateway $gateway): void
    {
        $message = SmsMessage::withoutGlobalScopes()->find($this->messageId);

        if (! $message || $message->status === 'sent') {
            return;
        }

        $message->increment('attempts');

        try {
            $id = $gateway->send($message->to, $message->body);
            $message->update(['status' => 'sent', 'provider_id' => $id, 'error' => null, 'sent_at' => now()]);
        } catch (SmsFailed $e) {
            $last = $e->permanent || $this->attempts() >= $this->tries;
            $message->update(['status' => $last ? 'failed' : 'queued', 'error' => mb_substr($e->getMessage(), 0, 250)]);

            if (! $last) {
                throw $e;
            }
        }
    }
}
