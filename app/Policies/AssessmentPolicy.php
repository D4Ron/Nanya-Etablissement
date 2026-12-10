<?php

namespace App\Policies;

class AssessmentPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'grades';
    }
}
