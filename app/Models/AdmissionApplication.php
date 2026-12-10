<?php

namespace App\Models;

use App\Enums\AdmissionStatus;
use App\Enums\Gender;
use App\Enums\GuardianRelationship;
use App\Models\Concerns\BelongsToEstablishment;
use App\Services\DocumentNumber;
use Illuminate\Database\Eloquent\Casts\Attribute;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** An admission request, from submission to enrolment. */
class AdmissionApplication extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return [
            'status' => AdmissionStatus::class, 'gender' => Gender::class,
            'guardian_relationship' => GuardianRelationship::class,
            'birth_date' => 'date', 'test_on' => 'date', 'test_score' => 'float',
        ];
    }

    protected static function booted(): void
    {
        static::creating(function (self $application): void {
            $application->status ??= AdmissionStatus::Submitted;
            $application->reference ??= app(DocumentNumber::class)->next($application->establishment, 'admission', 'ADM');
        });
    }

    protected function establishmentReferences(): array
    {
        return ['academic_year_id' => AcademicYear::class, 'level_id' => Level::class, 'student_id' => Student::class];
    }

    protected function fullName(): Attribute
    {
        return Attribute::get(fn () => trim("{$this->first_name} {$this->last_name}"));
    }

    public function documents(): \Illuminate\Database\Eloquent\Relations\BelongsToMany
    {
        return $this->belongsToMany(RequiredDocument::class)->withTimestamps();
    }

    /** Documents asked for at this level. */
    public function requiredDocuments(): \Illuminate\Support\Collection
    {
        return RequiredDocument::where('establishment_id', $this->establishment_id)
            ->where(fn ($query) => $query->whereNull('cycle_id')->orWhere('cycle_id', $this->level?->cycle_id))
            ->orderBy('name')->get();
    }

    public function missingDocuments(): \Illuminate\Support\Collection
    {
        return $this->requiredDocuments()->where('is_mandatory', true)->whereNotIn('id', $this->documents()->pluck('required_documents.id'))->values();
    }

    public function academicYear(): BelongsTo { return $this->belongsTo(AcademicYear::class); }
    public function level(): BelongsTo { return $this->belongsTo(Level::class); }
    public function student(): BelongsTo { return $this->belongsTo(Student::class); }
}
