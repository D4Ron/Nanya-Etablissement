<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** Money received, as the bank reports it. */
class BankStatementLine extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['amount' => 'float', 'booked_on' => 'date'];
    }

    protected function establishmentReferences(): array
    {
        return ['payment_id' => Payment::class];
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

    public function payment(): BelongsTo { return $this->belongsTo(Payment::class); }
}
