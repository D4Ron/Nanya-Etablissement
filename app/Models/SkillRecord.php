<?php

namespace App\Models;

use App\Enums\SkillDomain;
use App\Enums\SkillLevel;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** Preschool follow-up: a skill observed for a child in a period. */
class SkillRecord extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['domain' => SkillDomain::class, 'level' => SkillLevel::class];
    }

    protected function inferEstablishmentId(): ?int { return $this->student?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['student_id' => Student::class, 'academic_period_id' => AcademicPeriod::class];
    }

    public function student(): BelongsTo { return $this->belongsTo(Student::class); }
    public function period(): BelongsTo { return $this->belongsTo(AcademicPeriod::class, 'academic_period_id'); }
}
