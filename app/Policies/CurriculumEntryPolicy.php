<?php

namespace App\Policies;

class CurriculumEntryPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'subjects';
    }
}
