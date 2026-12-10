<?php

namespace App\Policies;

class FeeItemPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'finance';
    }
}
