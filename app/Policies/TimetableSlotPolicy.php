<?php

namespace App\Policies;

class TimetableSlotPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'teaching';
    }
}
