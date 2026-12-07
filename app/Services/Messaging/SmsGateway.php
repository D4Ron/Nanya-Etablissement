<?php

namespace App\Services\Messaging;

/**
 * Sends a text message. The real provider (a local SMS aggregator, or
 * WhatsApp Business) is plugged in here once its account is validated;
 * nothing else in the app knows which one it is.
 */
interface SmsGateway
{
    public function send(string $to, string $message): void;
}
