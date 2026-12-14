<?php

namespace App\Models;

use App\Enums\Gender;
use App\Enums\StudentStatus;
use App\Models\Concerns\BelongsToEstablishment;
use App\Services\MatriculeGenerator;
use Illuminate\Database\Eloquent\Casts\Attribute;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\BelongsToMany;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Database\Eloquent\Relations\HasOne;
use Illuminate\Database\Eloquent\SoftDeletes;

/** A pupil or student. The matricule is issued automatically and never changes. */
class Student extends Model
{
    use \App\Models\Concerns\NormalizesPhones, BelongsToEstablishment, \Illuminate\Notifications\Notifiable, SoftDeletes;

    protected array $phoneAttributes = ['phone'];

    protected $guarded = ['id', 'establishment_id', 'matricule'];

    protected function casts(): array
    {
        return ['gender' => Gender::class, 'status' => StudentStatus::class, 'birth_date' => 'date'];
    }

    protected static function booted(): void
    {
        static::creating(function (self $student): void {
            if (blank($student->matricule)) {
                $establishment = Establishment::findOrFail($student->establishment_id);
                $student->matricule = app(MatriculeGenerator::class)->next($establishment);
            }
        });

        static::updating(function (self $student): void {
            if ($student->isDirty('matricule')) {
                $student->matricule = $student->getOriginal('matricule');
            }
        });
    }

    protected function fullName(): Attribute
    {
        return Attribute::get(fn () => trim("{$this->first_name} {$this->last_name}"));
    }

    protected function age(): Attribute
    {
        return Attribute::get(fn () => $this->birth_date?->age);
    }

    public function routeNotificationForSms(): ?string
    {
        return $this->phone;
    }

    /** University students are adults: the school writes to them, not to their parents. */
    public function isUniversityStudent(): bool
    {
        return $this->enrolments()->withoutGlobalScopes()
            ->whereIn('school_class_id', SchoolClass::withoutGlobalScopes()->select('school_classes.id')
                ->join('levels', 'levels.id', '=', 'school_classes.level_id')
                ->join('cycles', 'cycles.id', '=', 'levels.cycle_id')
                ->where('cycles.type', \App\Enums\CycleType::University->value))
            ->exists();
    }

    public function user(): BelongsTo { return $this->belongsTo(User::class); }
    public function authorizedPickups(): HasMany { return $this->hasMany(AuthorizedPickup::class); }
    public function grades(): HasMany { return $this->hasMany(Grade::class); }
    public function attendanceRecords(): HasMany { return $this->hasMany(AttendanceRecord::class)->latest('date'); }
    public function invoices(): HasMany { return $this->hasMany(Invoice::class)->latest('issued_on'); }
    public function skillRecords(): HasMany { return $this->hasMany(SkillRecord::class); }
    public function enrolments(): HasMany { return $this->hasMany(Enrolment::class)->latest('enrolled_on'); }

    public function guardians(): BelongsToMany
    {
        return $this->belongsToMany(Guardian::class)
            ->using(GuardianStudent::class)
            ->withPivot(['relationship', 'is_primary_contact', 'is_payer', 'can_pick_up'])
            ->withTimestamps();
    }

    /** Enrolment in the establishment's current academic year, if any. */
    public function currentEnrolment(): HasOne
    {
        return $this->hasOne(Enrolment::class)->ofMany(
            ['id' => 'max'],
            fn ($q) => $q->whereHas('academicYear', fn ($y) => $y->where('is_current', true)),
        );
    }
}
