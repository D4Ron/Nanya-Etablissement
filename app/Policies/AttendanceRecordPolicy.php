<?php

namespace App\Policies;

class AttendanceRecordPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'attendance';
    }
}
