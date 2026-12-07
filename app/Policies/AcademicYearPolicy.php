<?php

namespace App\Policies;

class AcademicYearPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'academic_years';
    }
}
