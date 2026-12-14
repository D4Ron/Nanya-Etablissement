<?php

namespace App\Services\Messaging;

use App\Jobs\SendSms;
use App\Models\SmsMessage;
use App\Support\Phone;
use Illuminate\Notifications\Notification;

/**
 * Notification channel: $notification->toSms() to $notifiable->routeNotificationFor('sms').
 * Every message is recorded, then sent by a queued job that retries when the
 * provider is down, so a roll call never waits on the SMS network.
 */
class SmsChannel
{
    public function __construct(private SmsGateway $gateway) {}

    public function send(object $notifiable, Notification $notification): void
    {
        $raw = $notifiable->routeNotificationFor('sms', $notification);

        if (! $raw || ! method_exists($notification, 'toSms')) {
            return;
        }

        $establishment = $notifiable instanceof \Illuminate\Database\Eloquent\Model ? ($notifiable->getAttributes()['establishment_id'] ?? null) : null;
        $country = $establishment ? \App\Models\Establishment::find($establishment)?->country : null;
        $to = Phone::normalize($raw, $country) ?? $raw;

        $message = SmsMessage::create([
            'establishment_id' => $establishment,
            'to' => $to,
            'body' => $notification->toSms($notifiable),
            'kind' => class_basename($notification),
        ]);

        // The log gateway has nothing to wait for; real providers go through the queue.
        if ($this->gateway instanceof LogSmsGateway) {
            SendSms::dispatchSync($message->id);
        } else {
            SendSms::dispatch($message->id)->afterCommit();
        }
    }
}
