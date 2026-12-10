<?php

namespace App\Policies;

class GradePolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'grades';
    }
}
