<?php

namespace App\Policies;

class CampusPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'campuses';
    }
}
