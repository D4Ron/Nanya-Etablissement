<?php

namespace App\Models;

use App\Enums\GuardianRelationship;
use Illuminate\Database\Eloquent\Relations\Pivot;
use LogicException;

class GuardianStudent extends Pivot
{
    public $incrementing = true;

    protected function casts(): array
    {
        return [
            'relationship' => GuardianRelationship::class,
            'is_primary_contact' => 'boolean',
            'is_payer' => 'boolean',
            'can_pick_up' => 'boolean',
        ];
    }

    protected static function booted(): void
    {
        // A guardian can only be linked to a child of the same establishment.
        static::saving(function (self $pivot): void {
            $g = Guardian::withoutGlobalScopes()->find($pivot->guardian_id);
            $s = Student::withoutGlobalScopes()->find($pivot->student_id);

            if ($g && $s && $g->establishment_id !== $s->establishment_id) {
                throw new LogicException('Guardian and student belong to different establishments.');
            }
        });
    }
}
