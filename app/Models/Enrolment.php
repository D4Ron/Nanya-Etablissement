<?php

namespace App\Models;

use App\Enums\EnrolmentStatus;
use App\Enums\EnrolmentType;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Validation\ValidationException;

/** A student's place in a class for one academic year (inscription or réinscription). */
class Enrolment extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['type' => EnrolmentType::class, 'status' => EnrolmentStatus::class, 'enrolled_on' => 'date'];
    }

    protected static function booted(): void
    {
        static::saving(function (self $e): void {
            $class = SchoolClass::withoutGlobalScopes()->find($e->school_class_id);

            // The year always follows the class.
            if ($class) {
                $e->academic_year_id = $class->academic_year_id;
            }

            $e->enrolled_on ??= now();
            $e->status ??= EnrolmentStatus::Active;
            $e->type ??= Enrolment::withoutGlobalScopes()->where('student_id', $e->student_id)->whereKeyNot($e->getKey())->exists()
                ? EnrolmentType::ReEnrolment
                : EnrolmentType::New;

            $duplicate = Enrolment::withoutGlobalScopes()
                ->where('student_id', $e->student_id)
                ->where('academic_year_id', $e->academic_year_id)
                ->whereKeyNot($e->getKey())
                ->exists();

            if ($duplicate) {
                throw ValidationException::withMessages([
                    'school_class_id' => 'Cet apprenant est déjà inscrit pour cette année scolaire.',
                ]);
            }

            if ($class && $e->isDirty('school_class_id') && $e->status === EnrolmentStatus::Active && $class->isFull()) {
                throw ValidationException::withMessages([
                    'school_class_id' => "La classe {$class->name} a atteint sa capacité ({$class->capacity}).",
                ]);
            }
        });
    }

    protected function inferEstablishmentId(): ?int
    {
        return $this->student?->establishment_id;
    }

    protected function establishmentReferences(): array
    {
        return [
            'student_id' => Student::class,
            'school_class_id' => SchoolClass::class,
            'academic_year_id' => AcademicYear::class,
        ];
    }

    public function student(): BelongsTo { return $this->belongsTo(Student::class)->withTrashed(); }
    public function schoolClass(): BelongsTo { return $this->belongsTo(SchoolClass::class); }
    public function academicYear(): BelongsTo { return $this->belongsTo(AcademicYear::class); }
    public function decision(): \Illuminate\Database\Eloquent\Relations\HasOne { return $this->hasOne(YearDecision::class); }
    public function invoice(): \Illuminate\Database\Eloquent\Relations\HasOne { return $this->hasOne(Invoice::class); }
}
