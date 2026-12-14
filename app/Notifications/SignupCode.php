<?php

namespace App\Notifications;

use App\Services\Messaging\SmsChannel;
use Illuminate\Notifications\Notification;

/** The one-time code a family types to create its access. */
class SignupCode extends Notification
{
    public function __construct(public string $code) {}

    public function via(object $notifiable): array
    {
        return [SmsChannel::class];
    }

    public function toSms(object $notifiable): string
    {
        return "NANYA: votre code d'acces est {$this->code}. Il expire dans 10 minutes. Ne le communiquez a personne, l'ecole ne vous le demandera jamais.";
    }
}
