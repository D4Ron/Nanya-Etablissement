<?php

namespace App\Policies;

class SchoolClassPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'school_classes';
    }
}
