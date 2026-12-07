<?php

namespace App\Models;

use App\Enums\CycleType;
use App\Enums\PeriodType;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** Préscolaire, primaire, collège, lycée or université, as run by one establishment. */
class Cycle extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['type' => CycleType::class, 'period_type' => PeriodType::class];
    }

    protected static function booted(): void
    {
        static::creating(function (self $c): void {
            $c->name ??= $c->type?->getLabel();
            $c->period_type ??= $c->type?->defaultPeriodType();
        });
    }

    public function levels(): HasMany { return $this->hasMany(Level::class)->orderBy('position'); }
}
