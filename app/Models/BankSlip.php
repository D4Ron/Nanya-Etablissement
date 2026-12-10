<?php

namespace App\Models;

use App\Enums\BankSlipStatus;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A bank slip handed in by a student. It counts as paid only once found on the bank statement. */
class BankSlip extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['amount' => 'float', 'paid_on' => 'date', 'status' => BankSlipStatus::class];
    }

    protected function establishmentReferences(): array
    {
        return ['invoice_id' => Invoice::class];
    }

    /** References are typed by hand: compare letters and digits only. */
    public static function key(?string $reference): ?string
    {
        $key = preg_replace('/[^A-Z0-9]/', '', strtoupper((string) $reference));

        return $key === '' ? null : $key;
    }

    protected static function booted(): void
    {
        static::saving(function (self $model): void {
            $model->reference_key = self::key($model->reference);
        });
    }

    public function invoice(): BelongsTo { return $this->belongsTo(Invoice::class); }
    public function payment(): BelongsTo { return $this->belongsTo(Payment::class); }
    public function recorder(): BelongsTo { return $this->belongsTo(User::class, 'recorded_by'); }
}
