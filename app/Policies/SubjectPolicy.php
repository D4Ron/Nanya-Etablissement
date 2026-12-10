<?php

namespace App\Policies;

class SubjectPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'subjects';
    }
}
