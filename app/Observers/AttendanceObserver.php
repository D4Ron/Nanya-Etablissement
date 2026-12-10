<?php

namespace App\Observers;

use App\Enums\AttendanceStatus;
use App\Models\AttendanceRecord;
use App\Notifications\AbsenceRecorded;
use App\Services\Messaging\GuardianNotifier;

/** Families hear about an absence or a lateness as soon as it is recorded. */
class AttendanceObserver
{
    public function created(AttendanceRecord $record): void
    {
        $this->notifyIfMissing($record);
    }

    /** Only a change of status warns again (editing the reason does not). */
    public function updated(AttendanceRecord $record): void
    {
        if ($record->wasChanged('status')) {
            $this->notifyIfMissing($record);
        }
    }

    private function notifyIfMissing(AttendanceRecord $record): void
    {
        if (in_array($record->status, [AttendanceStatus::Absent, AttendanceStatus::Late], true)) {
            app(GuardianNotifier::class)->notify($record->student, new AbsenceRecorded($record));
        }
    }
}
