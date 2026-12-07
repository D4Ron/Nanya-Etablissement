<?php

namespace App\Policies;

class EnrolmentPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'enrolments';
    }
}
