<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use App\Services\Timetable\TimetableConflicts;
use Illuminate\Database\Eloquent\Casts\Attribute;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Validation\ValidationException;

/** A weekly lesson: class + subject + teacher (through the assignment), room, day and hours. */
class TimetableSlot extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    public const DAYS = [1 => 'Lundi', 2 => 'Mardi', 3 => 'Mercredi', 4 => 'Jeudi', 5 => 'Vendredi', 6 => 'Samedi'];

    protected function casts(): array
    {
        return ['weekday' => 'integer'];
    }

    protected static function booted(): void
    {
        static::saving(function (self $slot): void {
            if (substr($slot->ends_at, 0, 5) <= substr($slot->starts_at, 0, 5)) {
                throw ValidationException::withMessages(['ends_at' => 'La fin doit être après le début.']);
            }

            if ($conflicts = app(TimetableConflicts::class)->for($slot)) {
                throw ValidationException::withMessages(['starts_at' => $conflicts]);
            }
        });
    }

    protected function inferEstablishmentId(): ?int { return $this->assignment?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['teaching_assignment_id' => TeachingAssignment::class, 'room_id' => Room::class];
    }

    protected function dayName(): Attribute
    {
        return Attribute::get(fn () => self::DAYS[$this->weekday] ?? '?');
    }

    protected function hours(): Attribute
    {
        return Attribute::get(fn () => substr($this->starts_at, 0, 5).' – '.substr($this->ends_at, 0, 5));
    }

    public function assignment(): BelongsTo { return $this->belongsTo(TeachingAssignment::class, 'teaching_assignment_id'); }
    public function room(): BelongsTo { return $this->belongsTo(Room::class); }
}
