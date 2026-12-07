<?php

namespace App\Services\Messaging;

use Illuminate\Notifications\Notification;

/** Notification channel: $notification->toSms() sent to $notifiable->routeNotificationFor('sms'). */
class SmsChannel
{
    public function __construct(private SmsGateway $gateway) {}

    public function send(object $notifiable, Notification $notification): void
    {
        $to = $notifiable->routeNotificationFor('sms', $notification);

        if ($to && method_exists($notification, 'toSms')) {
            $this->gateway->send($to, $notification->toSms($notifiable));
        }
    }
}
