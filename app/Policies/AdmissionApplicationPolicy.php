<?php

namespace App\Policies;

class AdmissionApplicationPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'admissions';
    }
}
