<?php

namespace App\Services\Messaging;

use Illuminate\Support\Facades\Log;

/** Development and tests: writes messages to the log instead of sending them. */
class LogSmsGateway implements SmsGateway
{
    /** @var list<array{to: string, message: string}> kept for tests */
    public array $sent = [];

    public function send(string $to, string $message): ?string
    {
        $this->sent[] = compact('to', 'message');
        Log::info("[SMS] {$to}: {$message}");

        return null;
    }
}
