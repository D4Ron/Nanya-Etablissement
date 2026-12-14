<?php

namespace App\Services\Messaging;

/**
 * Sends a text message through the configured provider (config/services.php,
 * "sms"). Nothing else in the app knows which provider it is.
 */
interface SmsGateway
{
    /**
     * @return string|null the provider's message id, when it gives one
     *
     * @throws SmsFailed when the provider refuses the message
     */
    public function send(string $to, string $message): ?string;
}
