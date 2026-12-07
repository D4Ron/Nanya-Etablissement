<?php

namespace App\Policies;

class CyclePolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'cycles';
    }
}
