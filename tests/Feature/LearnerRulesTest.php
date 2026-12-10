<?php

namespace Tests\Feature;

use App\Enums\EnrolmentType;
use App\Enums\Gender;
use App\Models\AcademicYear;
use App\Models\Enrolment;
use App\Models\SchoolClass;
use App\Models\Student;
use Illuminate\Validation\ValidationException;

class LearnerRulesTest extends SchoolTestCase
{
    private function newStudent(string $first = 'Test'): Student
    {
        return Student::create(['first_name' => $first, 'last_name' => 'NOUVEAU', 'gender' => Gender::Female]);
    }

    public function test_matricules_follow_the_sequence_of_each_establishment(): void
    {
        $this->enter('tokoin');
        $yy = now()->format('y');
        $next = fn () => sprintf('%05d', Student::withTrashed()->count() + 1);
        $this->assertSame("NY-{$yy}-".$next(), $this->newStudent()->matricule);
        $this->assertSame("NY-{$yy}-".$next(), $this->newStudent()->matricule);

        $this->enter('bujumbura');
        $this->assertSame("NB-{$yy}-".$next(), $this->newStudent()->matricule);
    }

    public function test_matricule_cannot_be_changed(): void
    {
        $this->enter('tokoin');
        $student = $this->newStudent();
        $original = $student->matricule;

        $student->forceFill(['matricule' => 'NY-00-99999'])->save();

        $this->assertSame($original, $student->fresh()->matricule);
    }

    public function test_enrolment_takes_its_year_from_the_class(): void
    {
        $this->enter('tokoin');
        $class = SchoolClass::where('name', '3ème A')->firstOrFail();

        $enrolment = Enrolment::create(['student_id' => $this->newStudent()->id, 'school_class_id' => $class->id]);

        $this->assertSame($class->academic_year_id, $enrolment->academic_year_id);
        $this->assertSame(EnrolmentType::New, $enrolment->type);
    }

    public function test_one_enrolment_per_student_and_year(): void
    {
        $this->enter('tokoin');
        $classes = SchoolClass::orderBy('id')->take(2)->get();
        $student = $this->newStudent();
        Enrolment::create(['student_id' => $student->id, 'school_class_id' => $classes[0]->id]);

        $this->expectException(ValidationException::class);
        Enrolment::create(['student_id' => $student->id, 'school_class_id' => $classes[1]->id]);
    }

    public function test_a_full_class_refuses_new_enrolments(): void
    {
        $this->enter('tokoin');
        $class = SchoolClass::where('name', '3ème A')->firstOrFail();
        $class->update(['capacity' => $class->activeEnrolments()->count() + 1]);

        Enrolment::create(['student_id' => $this->newStudent('Un')->id, 'school_class_id' => $class->id]);

        $this->expectException(ValidationException::class);
        Enrolment::create(['student_id' => $this->newStudent('Deux')->id, 'school_class_id' => $class->id]);
    }

    public function test_only_one_current_year_per_establishment(): void
    {
        $tokoin = $this->enter('tokoin');
        $next = AcademicYear::create(['name' => '2027 – 2028', 'starts_on' => '2027-09-06', 'ends_on' => '2028-07-01', 'is_current' => true]);

        $this->assertSame([$next->id], AcademicYear::where('is_current', true)->pluck('id')->all());

        // The other establishment keeps its own current year.
        $this->enter('bujumbura');
        $this->assertSame(1, AcademicYear::where('is_current', true)->count());
    }

    public function test_year_end_must_follow_its_start(): void
    {
        $this->enter('tokoin');

        $this->expectException(ValidationException::class);
        AcademicYear::create(['name' => 'Erreur', 'starts_on' => '2027-09-06', 'ends_on' => '2027-01-01']);
    }
}
