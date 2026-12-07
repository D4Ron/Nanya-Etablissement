<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** One fee on an invoice, with its due date (the instalment plan). */
class InvoiceLine extends Model
{

    protected $guarded = ['id'];

    protected function casts(): array
    {
        return ['amount' => 'float', 'due_on' => 'date'];
    }

    public function invoice(): BelongsTo { return $this->belongsTo(Invoice::class); }
    public function feeItem(): BelongsTo { return $this->belongsTo(FeeItem::class); }
}
