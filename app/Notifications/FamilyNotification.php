<?php

namespace App\Notifications;

use App\Models\User;
use App\Services\Messaging\SmsChannel;
use Filament\Notifications\Notification as FilamentNotification;
use Illuminate\Notifications\Notification;

/**
 * Base for messages to families: in the portal (database) for user accounts,
 * by SMS for guardian records. Subclasses give a title and a body.
 */
abstract class FamilyNotification extends Notification
{
    abstract protected function title(): string;

    abstract protected function body(): string;

    public function via(object $notifiable): array
    {
        return $notifiable instanceof User ? ['database'] : [SmsChannel::class];
    }

    public function toDatabase(object $notifiable): array
    {
        return FilamentNotification::make()->title($this->title())->body($this->body())->getDatabaseMessage();
    }

    public function toSms(object $notifiable): string
    {
        return 'NANYA: '.$this->title().'. '.$this->body();
    }
}
