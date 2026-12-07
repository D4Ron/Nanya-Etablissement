<?php

namespace App\Policies;

class LevelPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'levels';
    }
}
