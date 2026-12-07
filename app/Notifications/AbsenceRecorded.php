<?php

namespace App\Notifications;

use App\Enums\AttendanceStatus;
use App\Models\AttendanceRecord;

class AbsenceRecorded extends FamilyNotification
{
    public function __construct(public AttendanceRecord $record) {}

    protected function title(): string
    {
        $what = $this->record->status === AttendanceStatus::Late ? 'Retard' : 'Absence';

        return "{$what} de {$this->record->student->first_name}";
    }

    protected function body(): string
    {
        $when = $this->record->date->format('d/m/Y');
        $slot = $this->record->slot ? " ({$this->record->slot->assignment->subject->name}, {$this->record->slot->hours})" : '';
        $late = $this->record->minutes_late ? " — {$this->record->minutes_late} min" : '';

        return "Le {$when}{$slot}{$late}. Merci de contacter la vie scolaire si l’absence est justifiée.";
    }
}
