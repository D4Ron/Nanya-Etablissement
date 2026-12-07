<?php

namespace App\Policies;

class StudentPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'students';
    }
}
