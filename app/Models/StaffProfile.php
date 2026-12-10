<?php

namespace App\Models;

use App\Enums\StaffPosition;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Casts\Attribute;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\BelongsToMany;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A teacher or agent of the establishment, linked to their (global) user account. */
class StaffProfile extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['position' => StaffPosition::class, 'hired_on' => 'date'];
    }

    public const CONTRACTS = ['full_time' => 'Temps plein', 'part_time' => 'Temps partiel'];

    protected function name(): Attribute
    {
        return Attribute::get(fn () => $this->user?->name);
    }

    public function user(): BelongsTo { return $this->belongsTo(User::class); }
    public function subjects(): BelongsToMany { return $this->belongsToMany(Subject::class, 'staff_profile_subject'); }
    public function assignments(): HasMany { return $this->hasMany(TeachingAssignment::class); }

    /** Hours already given to this teacher in the classes of a year. */
    public function assignedHours(?int $academicYearId = null): float
    {
        return (float) $this->assignments()
            ->when($academicYearId, fn ($query) => $query->whereHas('schoolClass', fn ($c) => $c->where('academic_year_id', $academicYearId)))
            ->sum('weekly_hours');
    }
}
