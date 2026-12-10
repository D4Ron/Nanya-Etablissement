<?php

namespace App\Policies;

class FacultyPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'cycles';
    }
}
