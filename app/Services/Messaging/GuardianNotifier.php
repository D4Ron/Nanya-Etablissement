<?php

namespace App\Services\Messaging;

use App\Models\Guardian;
use App\Models\Student;
use Illuminate\Notifications\Notification;

/**
 * Tells a student's family (at university, the student): a text message to every guardian's phone, and a
 * notification in the parent portal for guardians who have an account.
 */
class GuardianNotifier
{
    public function notify(Student $student, Notification $notification): void
    {
        if ($student->isUniversityStudent()) {
            $student->notify($notification);
            $student->user?->notify($notification);

            return;
        }

        $guardians = $student->guardians()->withoutGlobalScopes()->get();

        foreach ($guardians as $guardian) {
            /** @var Guardian $guardian */
            $guardian->notify($notification);
            $guardian->user?->notify($notification);
        }
    }
}
