<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** A subject in a level's programme, with its coefficient (or LMD credits) and weekly hours. */
class CurriculumEntry extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected $table = 'level_subject';

    protected function casts(): array
    {
        return ['coefficient' => 'float', 'weekly_hours' => 'float', 'credits' => 'integer'];
    }

    protected function inferEstablishmentId(): ?int { return $this->level?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['level_id' => Level::class, 'subject_id' => Subject::class];
    }

    public function level(): BelongsTo { return $this->belongsTo(Level::class); }
    public function subject(): BelongsTo { return $this->belongsTo(Subject::class); }
}
