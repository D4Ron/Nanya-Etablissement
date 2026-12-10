<?php

namespace App\Policies;

class YearDecisionPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'grades';
    }
}
