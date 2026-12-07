<?php

namespace App\Models;

use App\Enums\PeriodType;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** A trimester or semester inside an academic year. */
class AcademicPeriod extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['type' => PeriodType::class, 'starts_on' => 'date', 'ends_on' => 'date'];
    }

    protected function inferEstablishmentId(): ?int
    {
        return $this->academicYear?->establishment_id;
    }

    protected function establishmentReferences(): array
    {
        return ['academic_year_id' => AcademicYear::class];
    }

    public function academicYear(): BelongsTo { return $this->belongsTo(AcademicYear::class); }
}
