<?php

namespace App\Models;

use App\Enums\AssessmentType;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A test, homework or exam in one subject of one class, for a period. */
class Assessment extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['type' => AssessmentType::class, 'held_on' => 'date', 'max_score' => 'float', 'weight' => 'float', 'published_at' => 'datetime'];
    }

    protected function inferEstablishmentId(): ?int { return $this->assignment?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['teaching_assignment_id' => TeachingAssignment::class, 'academic_period_id' => AcademicPeriod::class];
    }

    public function assignment(): BelongsTo { return $this->belongsTo(TeachingAssignment::class, 'teaching_assignment_id'); }
    public function period(): BelongsTo { return $this->belongsTo(AcademicPeriod::class, 'academic_period_id'); }
    public function grades(): HasMany { return $this->hasMany(Grade::class); }

    public function isPublished(): bool { return $this->published_at !== null; }
}
