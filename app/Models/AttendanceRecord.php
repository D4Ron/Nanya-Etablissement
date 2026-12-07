<?php

namespace App\Models;

use App\Enums\AttendanceStatus;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** Presence of a student on a day (or for one timetable slot). */
class AttendanceRecord extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['status' => AttendanceStatus::class, 'date' => 'date', 'is_justified' => 'boolean'];
    }

    protected function inferEstablishmentId(): ?int { return $this->student?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['student_id' => Student::class, 'school_class_id' => SchoolClass::class, 'timetable_slot_id' => TimetableSlot::class];
    }

    public function student(): BelongsTo { return $this->belongsTo(Student::class); }
    public function schoolClass(): BelongsTo { return $this->belongsTo(SchoolClass::class); }
    public function slot(): BelongsTo { return $this->belongsTo(TimetableSlot::class, 'timetable_slot_id'); }
    public function recorder(): BelongsTo { return $this->belongsTo(User::class, 'recorded_by'); }
}
