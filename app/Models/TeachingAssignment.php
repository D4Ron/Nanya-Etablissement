<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Casts\Attribute;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** Who teaches which subject to which class (and for how many hours a week). */
class TeachingAssignment extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['weekly_hours' => 'float'];
    }

    protected function inferEstablishmentId(): ?int { return $this->schoolClass?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['school_class_id' => SchoolClass::class, 'subject_id' => Subject::class, 'staff_profile_id' => StaffProfile::class];
    }

    /** "Mathématiques — 3ème A" */
    protected function label(): Attribute
    {
        return Attribute::get(fn () => "{$this->subject?->name} — {$this->schoolClass?->name}");
    }

    public function schoolClass(): BelongsTo { return $this->belongsTo(SchoolClass::class); }
    public function subject(): BelongsTo { return $this->belongsTo(Subject::class); }
    public function teacher(): BelongsTo { return $this->belongsTo(StaffProfile::class, 'staff_profile_id'); }
    public function slots(): HasMany { return $this->hasMany(TimetableSlot::class); }
    public function lessonLogs(): HasMany { return $this->hasMany(LessonLog::class); }
    public function assessments(): HasMany { return $this->hasMany(Assessment::class); }

    /** Coefficient from the level's curriculum, 1 when the subject is not listed. */
    public function coefficient(): float
    {
        return (float) (CurriculumEntry::query()
            ->where('level_id', $this->schoolClass->level_id)
            ->where('subject_id', $this->subject_id)
            ->value('coefficient') ?? 1);
    }
}
