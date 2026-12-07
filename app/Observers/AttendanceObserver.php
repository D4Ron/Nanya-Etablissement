<?php

namespace App\Observers;

use App\Enums\AttendanceStatus;
use App\Models\AttendanceRecord;
use App\Notifications\AbsenceRecorded;
use App\Services\Messaging\GuardianNotifier;

/** Families hear about an absence or a lateness as soon as it is recorded. */
class AttendanceObserver
{
    public function saved(AttendanceRecord $record): void
    {
        $missing = in_array($record->status, [AttendanceStatus::Absent, AttendanceStatus::Late], true);

        if ($missing && ($record->wasRecentlyCreated || $record->wasChanged('status'))) {
            app(GuardianNotifier::class)->notify($record->student, new AbsenceRecorded($record));
        }
    }
}
