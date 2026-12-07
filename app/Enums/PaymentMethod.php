<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

/** Moyen de paiement. */
enum PaymentMethod: string implements HasLabel
{
    case Cash = 'cash';
    case MobileMoney = 'mobile_money';
    case BankTransfer = 'bank_transfer';
    case Cheque = 'cheque';

    public function getLabel(): string
    {
        return match ($this) {
            self::Cash => 'Espèces',
            self::MobileMoney => 'Mobile Money',
            self::BankTransfer => 'Virement',
            self::Cheque => 'Chèque',
        };
    }
}
