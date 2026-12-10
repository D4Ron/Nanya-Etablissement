<?php

namespace App\Policies;

class PaymentPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'payments';
    }
}
