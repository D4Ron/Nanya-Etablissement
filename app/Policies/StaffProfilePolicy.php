<?php

namespace App\Policies;

class StaffProfilePolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'staff';
    }
}
