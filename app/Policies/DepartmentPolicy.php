<?php

namespace App\Policies;

class DepartmentPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'cycles';
    }
}
