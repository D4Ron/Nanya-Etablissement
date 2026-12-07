<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Validation\ValidationException;

/** A student's score in one assessment. */
class Grade extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['score' => 'float', 'is_absent' => 'boolean'];
    }

    protected static function booted(): void
    {
        static::saving(function (self $grade): void {
            $max = $grade->assessment?->max_score ?? 20;

            if ($grade->score !== null && ($grade->score < 0 || $grade->score > $max)) {
                throw ValidationException::withMessages(['score' => "La note doit être comprise entre 0 et {$max}."]);
            }

            if ($grade->is_absent) {
                $grade->score = null;
            }
        });
    }

    protected function inferEstablishmentId(): ?int { return $this->assessment?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['assessment_id' => Assessment::class, 'student_id' => Student::class];
    }

    public function assessment(): BelongsTo { return $this->belongsTo(Assessment::class); }
    public function student(): BelongsTo { return $this->belongsTo(Student::class); }

    /** Score brought back to /20. */
    public function onTwenty(): ?float
    {
        return $this->score === null ? null : $this->score / ($this->assessment->max_score ?: 20) * 20;
    }
}
