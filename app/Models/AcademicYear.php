<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Validation\ValidationException;

class AcademicYear extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['starts_on' => 'date', 'ends_on' => 'date', 'is_current' => 'boolean'];
    }

    protected static function booted(): void
    {
        static::saving(function (self $year): void {
            if ($year->starts_on && $year->ends_on && $year->ends_on->lte($year->starts_on)) {
                throw ValidationException::withMessages(['ends_on' => 'La fin de l’année doit être après son début.']);
            }
        });

        // Only one current year per establishment.
        static::saved(function (self $year): void {
            if ($year->is_current) {
                static::withoutGlobalScopes()
                    ->where('establishment_id', $year->establishment_id)
                    ->whereKeyNot($year->getKey())
                    ->where('is_current', true)
                    ->update(['is_current' => false]);
            }
        });
    }

    public function periods(): HasMany { return $this->hasMany(AcademicPeriod::class)->orderBy('position'); }
    public function schoolClasses(): HasMany { return $this->hasMany(SchoolClass::class); }
    public function enrolments(): HasMany { return $this->hasMany(Enrolment::class); }
}
