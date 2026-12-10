<?php

namespace App\Policies;

class SkillRecordPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'grades';
    }
}
