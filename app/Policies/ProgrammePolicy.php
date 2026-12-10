<?php

namespace App\Policies;

class ProgrammePolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'cycles';
    }
}
