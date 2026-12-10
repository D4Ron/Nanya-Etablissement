<?php

namespace App\Policies;

class TeachingAssignmentPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'teaching';
    }
}
