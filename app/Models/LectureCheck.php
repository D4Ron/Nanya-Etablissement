<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** Whether the lecturer gave a lesson on a date. */
class LectureCheck extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['date' => 'date'];
    }

    protected function establishmentReferences(): array
    {
        return ['timetable_slot_id' => TimetableSlot::class, 'staff_profile_id' => StaffProfile::class];
    }

    public const STATUSES = ['present' => 'Présent', 'late' => 'En retard', 'absent' => 'Absent'];

    public function slot(): BelongsTo { return $this->belongsTo(TimetableSlot::class, 'timetable_slot_id'); }
}
