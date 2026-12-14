<?php

namespace App\Models;

use Filament\Models\Contracts\HasCurrentTenantLabel;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\BelongsToMany;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Support\Str;

/**
 * The tenant. Every school-level record belongs to exactly one establishment.
 *
 * The has-many relations below are also what Filament uses to attach records
 * created in the back-office to the current establishment.
 */
class Establishment extends Model implements HasCurrentTenantLabel
{
    protected $guarded = ['id'];

    protected function casts(): array
    {
        return ['is_active' => 'boolean', 'show_rank' => 'boolean'];
    }

    protected static function booted(): void
    {
        static::creating(function (self $e): void {
            $e->slug ??= Str::slug($e->short_name ?: $e->name);
        });
    }

    public function getCurrentTenantLabel(): string
    {
        return 'Établissement';
    }

    public function country(): BelongsTo { return $this->belongsTo(Country::class); }
    public function schoolGroup(): BelongsTo { return $this->belongsTo(SchoolGroup::class); }
    public function users(): BelongsToMany { return $this->belongsToMany(User::class)->withTimestamps(); }

    public function campuses(): HasMany { return $this->hasMany(Campus::class); }
    public function academicYears(): HasMany { return $this->hasMany(AcademicYear::class); }
    public function academicPeriods(): HasMany { return $this->hasMany(AcademicPeriod::class); }
    public function cycles(): HasMany { return $this->hasMany(Cycle::class); }
    public function levels(): HasMany { return $this->hasMany(Level::class); }
    public function rooms(): HasMany { return $this->hasMany(Room::class); }
    public function schoolClasses(): HasMany { return $this->hasMany(SchoolClass::class); }
    public function students(): HasMany { return $this->hasMany(Student::class); }
    public function smsMessages(): HasMany { return $this->hasMany(SmsMessage::class); }
    public function onlinePayments(): HasMany { return $this->hasMany(OnlinePayment::class); }
    public function guardians(): HasMany { return $this->hasMany(Guardian::class); }
    public function authorizedPickups(): HasMany { return $this->hasMany(AuthorizedPickup::class); }
    public function enrolments(): HasMany { return $this->hasMany(Enrolment::class); }
    public function subjects(): HasMany { return $this->hasMany(Subject::class); }
    public function curriculumEntries(): HasMany { return $this->hasMany(CurriculumEntry::class); }
    public function staffProfiles(): HasMany { return $this->hasMany(StaffProfile::class); }
    public function teachingAssignments(): HasMany { return $this->hasMany(TeachingAssignment::class); }
    public function timetableSlots(): HasMany { return $this->hasMany(TimetableSlot::class); }
    public function lessonLogs(): HasMany { return $this->hasMany(LessonLog::class); }
    public function attendanceRecords(): HasMany { return $this->hasMany(AttendanceRecord::class); }
    public function assessments(): HasMany { return $this->hasMany(Assessment::class); }
    public function grades(): HasMany { return $this->hasMany(Grade::class); }
    public function yearDecisions(): HasMany { return $this->hasMany(YearDecision::class); }
    public function skillRecords(): HasMany { return $this->hasMany(SkillRecord::class); }
    public function admissionApplications(): HasMany { return $this->hasMany(AdmissionApplication::class); }
    public function feeItems(): HasMany { return $this->hasMany(FeeItem::class); }
    public function invoices(): HasMany { return $this->hasMany(Invoice::class); }
    public function payments(): HasMany { return $this->hasMany(Payment::class); }
    public function faculties(): HasMany { return $this->hasMany(Faculty::class); }
    public function departments(): HasMany { return $this->hasMany(Department::class); }
    public function programmes(): HasMany { return $this->hasMany(Programme::class); }
    public function requiredDocuments(): HasMany { return $this->hasMany(RequiredDocument::class); }
    public function bankSlips(): HasMany { return $this->hasMany(BankSlip::class); }
    public function bankStatementLines(): HasMany { return $this->hasMany(BankStatementLine::class); }
    public function lectureChecks(): HasMany { return $this->hasMany(LectureCheck::class); }
    public function auditLogs(): HasMany { return $this->hasMany(AuditLog::class); }

    public function isUniversity(): bool
    {
        return Cycle::withoutGlobalScopes()->where('establishment_id', $this->id)->where('type', \App\Enums\CycleType::University)->exists();
    }

    public function currentAcademicYear(): ?AcademicYear
    {
        return AcademicYear::withoutGlobalScopes()
            ->where('establishment_id', $this->getKey())
            ->where('is_current', true)
            ->first();
    }
}
