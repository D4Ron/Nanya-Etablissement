<?php

namespace App\Policies;

class GuardianPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'guardians';
    }
}
