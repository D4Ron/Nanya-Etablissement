<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** Cahier de texte: what was taught in a lesson, and the homework given. */
class LessonLog extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['taught_on' => 'date', 'homework_due_on' => 'date'];
    }

    protected function inferEstablishmentId(): ?int { return $this->assignment?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['teaching_assignment_id' => TeachingAssignment::class];
    }

    public function assignment(): BelongsTo { return $this->belongsTo(TeachingAssignment::class, 'teaching_assignment_id'); }
    public function author(): BelongsTo { return $this->belongsTo(User::class, 'author_id'); }
}
