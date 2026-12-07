<?php

namespace App\Policies;

class RoomPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'rooms';
    }
}
