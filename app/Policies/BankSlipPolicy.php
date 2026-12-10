<?php

namespace App\Policies;

class BankSlipPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'payments';
    }
}
