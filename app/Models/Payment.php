<?php

namespace App\Models;

use App\Enums\PaymentMethod;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** Money received against an invoice; each payment has its own receipt number. */
class Payment extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['amount' => 'float', 'paid_on' => 'date', 'method' => PaymentMethod::class];
    }

    protected function inferEstablishmentId(): ?int { return $this->invoice?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['invoice_id' => Invoice::class];
    }

    public function invoice(): BelongsTo { return $this->belongsTo(Invoice::class); }
    public function receiver(): BelongsTo { return $this->belongsTo(User::class, 'received_by'); }
}
