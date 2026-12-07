<?php

namespace App\Models;

use App\Enums\YearDecisionType;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** End-of-year decision for an enrolment (class council or jury). */
class YearDecision extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['decision' => YearDecisionType::class, 'annual_average' => 'float'];
    }

    protected function inferEstablishmentId(): ?int { return $this->enrolment?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['enrolment_id' => Enrolment::class];
    }

    public function enrolment(): BelongsTo { return $this->belongsTo(Enrolment::class); }
}
