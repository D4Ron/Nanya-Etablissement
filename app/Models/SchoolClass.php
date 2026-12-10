<?php

namespace App\Models;

use App\Enums\EnrolmentStatus;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A class group for one academic year: "3ème A" on the Tokoin campus in 2026 – 2027. */
class SchoolClass extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function inferEstablishmentId(): ?int
    {
        return $this->academicYear?->establishment_id;
    }

    protected function establishmentReferences(): array
    {
        return [
            'academic_year_id' => AcademicYear::class,
            'level_id' => Level::class,
            'campus_id' => Campus::class,
            'room_id' => Room::class,
            'programme_id' => Programme::class,
        ];
    }

    public function academicYear(): BelongsTo { return $this->belongsTo(AcademicYear::class); }
    public function level(): BelongsTo { return $this->belongsTo(Level::class); }
    public function programme(): BelongsTo { return $this->belongsTo(Programme::class); }
    public function campus(): BelongsTo { return $this->belongsTo(Campus::class); }
    public function room(): BelongsTo { return $this->belongsTo(Room::class); }
    public function enrolments(): HasMany { return $this->hasMany(Enrolment::class); }
    public function assignments(): HasMany { return $this->hasMany(TeachingAssignment::class); }

    /** Active students of the class, ordered for registers and report cards. */
    public function students(): \Illuminate\Support\Collection
    {
        return Student::query()
            ->whereHas('enrolments', fn ($query) => $query->where('school_class_id', $this->id)->where('status', EnrolmentStatus::Active))
            ->orderBy('last_name')->orderBy('first_name')
            ->get();
    }

    public function activeEnrolments(): HasMany
    {
        return $this->enrolments()->where('status', EnrolmentStatus::Active);
    }

    public function isFull(): bool
    {
        return $this->capacity !== null && $this->activeEnrolments()->count() >= $this->capacity;
    }
}
