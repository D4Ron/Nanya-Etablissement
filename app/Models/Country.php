<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** Country-level settings: currency, phone prefix, timezone (Togo, Burundi…). */
class Country extends Model
{
    protected $guarded = ['id'];

    public function establishments(): HasMany
    {
        return $this->hasMany(Establishment::class);
    }

    public function formatMoney(int|float $amount): string
    {
        return number_format($amount, $this->currency_decimals, ',', "\u{202F}").' '.$this->currency_symbol;
    }
}
