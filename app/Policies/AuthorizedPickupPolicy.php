<?php

namespace App\Policies;

/** Pickup authorisations follow the rights on the student file. */
class AuthorizedPickupPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'students';
    }
}
