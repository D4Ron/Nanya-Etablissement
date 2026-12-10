<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** A fee of the fee schedule: per year, for one level or for all of them. */
class FeeItem extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['amount' => 'float', 'due_on' => 'date', 'is_mandatory' => 'boolean'];
    }

    protected function establishmentReferences(): array
    {
        return ['academic_year_id' => AcademicYear::class, 'level_id' => Level::class, 'programme_id' => Programme::class];
    }

    public function academicYear(): BelongsTo { return $this->belongsTo(AcademicYear::class); }
    public function programme(): BelongsTo { return $this->belongsTo(Programme::class); }
    public function level(): BelongsTo { return $this->belongsTo(Level::class); }
}
