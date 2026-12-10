<?php

namespace App\Services\Admissions;

use App\Enums\AdmissionStatus;
use App\Models\AdmissionApplication;
use App\Models\Enrolment;
use App\Models\Guardian;
use App\Models\SchoolClass;
use App\Models\Student;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\ValidationException;

/** Turns an accepted application into a student file, a guardian and an enrolment. */
class AdmissionService
{
    public function enrol(AdmissionApplication $application, SchoolClass $class): Student
    {
        if ($application->status !== AdmissionStatus::Accepted) {
            throw ValidationException::withMessages(['status' => 'Seul un dossier accepté peut être inscrit.']);
        }

        if ((int) $class->level_id !== (int) $application->level_id || (int) $class->academic_year_id !== (int) $application->academic_year_id) {
            throw ValidationException::withMessages(['school_class_id' => 'La classe doit être du niveau et de l’année demandés.']);
        }

        if (($missing = $application->missingDocuments())->isNotEmpty()) {
            throw ValidationException::withMessages(['documents' => 'Dossier incomplet : '.$missing->pluck('name')->implode(', ').'.']);
        }

        return DB::transaction(function () use ($application, $class): Student {
            $student = Student::create([
                'first_name' => $application->first_name,
                'last_name' => $application->last_name,
                'gender' => $application->gender,
                'birth_date' => $application->birth_date,
                'phone' => $application->phone,
                'email' => $application->email,
            ]);

            // At university there may be no guardian. Otherwise,
            // reuse the guardian if the family already has a child here (same phone).
            if (filled($application->guardian_phone)) {
                [$first, $last] = $this->splitName($application->guardian_name);
                $guardian = Guardian::firstOrCreate(
                    ['phone' => $application->guardian_phone],
                    ['first_name' => $first, 'last_name' => $last ?: $application->last_name, 'email' => $application->guardian_email],
                );

                $student->guardians()->attach($guardian->id, [
                    'relationship' => $application->guardian_relationship,
                    'is_primary_contact' => true,
                    'is_payer' => true,
                    'can_pick_up' => true,
                ]);
            }

            Enrolment::create(['student_id' => $student->id, 'school_class_id' => $class->id]);

            $application->update(['status' => AdmissionStatus::Enrolled, 'student_id' => $student->id]);

            return $student;
        });
    }

    /** "Kodjo MENSAH" → ["Kodjo", "MENSAH"] */
    private function splitName(string $name): array
    {
        $parts = preg_split('/\s+/', trim($name));

        return count($parts) > 1 ? [implode(' ', array_slice($parts, 0, -1)), end($parts)] : [$name, ''];
    }
}
