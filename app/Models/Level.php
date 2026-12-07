<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A grade inside a cycle: CP1, CM2, 3ème, Terminale, L2… */
class Level extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function inferEstablishmentId(): ?int
    {
        return $this->cycle?->establishment_id;
    }

    protected function establishmentReferences(): array
    {
        return ['cycle_id' => Cycle::class];
    }

    public function cycle(): BelongsTo { return $this->belongsTo(Cycle::class); }
    public function schoolClasses(): HasMany { return $this->hasMany(SchoolClass::class); }
    public function curriculum(): HasMany { return $this->hasMany(CurriculumEntry::class); }

    /** Last level of its cycle (Terminale, M2…): passing it means graduating. */
    public function isFinal(): bool
    {
        return ! static::where('cycle_id', $this->cycle_id)->where('position', '>', $this->position)->exists();
    }
}
