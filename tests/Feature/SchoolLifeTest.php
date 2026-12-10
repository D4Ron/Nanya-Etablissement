<?php

namespace Tests\Feature;

use App\Enums\AdmissionStatus;
use App\Enums\AttendanceStatus;
use App\Enums\PaymentMethod;
use App\Models\AcademicPeriod;
use App\Models\AdmissionApplication;
use App\Models\Assessment;
use App\Models\AttendanceRecord;
use App\Models\AuditLog;
use App\Models\Grade;
use App\Models\Invoice;
use App\Models\SchoolClass;
use App\Models\Student;
use App\Models\TimetableSlot;
use App\Services\Admissions\AdmissionService;
use App\Services\Billing\BillingService;
use App\Services\Documents\PdfDocuments;
use App\Services\Grading\GradeBook;
use App\Services\Messaging\LogSmsGateway;
use App\Services\Messaging\SmsGateway;
use Illuminate\Validation\ValidationException;

/** Modules C to F: timetable, grades, attendance, admissions, billing, audit, documents. */
class SchoolLifeTest extends SchoolTestCase
{
    private function class(string $name): SchoolClass
    {
        return SchoolClass::where('name', $name)->firstOrFail();
    }

    public function test_a_teacher_cannot_be_booked_twice_at_the_same_time(): void
    {
        $this->enter('tokoin');
        $slot = TimetableSlot::with('assignment')->whereHas('assignment.teacher')->first();
        $other = $slot->assignment->teacher->assignments()->where('id', '!=', $slot->teaching_assignment_id)->first();

        $this->expectException(ValidationException::class);
        TimetableSlot::create(['teaching_assignment_id' => $other->id, 'weekday' => $slot->weekday, 'starts_at' => $slot->starts_at, 'ends_at' => $slot->ends_at]);
    }

    public function test_a_class_cannot_have_two_lessons_at_once(): void
    {
        $this->enter('tokoin');
        $slot = TimetableSlot::with('assignment.schoolClass')->first();
        $sibling = $slot->assignment->schoolClass->assignments()->where('id', '!=', $slot->teaching_assignment_id)->first();

        try {
            TimetableSlot::create(['teaching_assignment_id' => $sibling->id, 'weekday' => $slot->weekday, 'starts_at' => $slot->starts_at, 'ends_at' => $slot->ends_at]);
            $this->fail('Overlap accepted');
        } catch (ValidationException $e) {
            $this->assertStringContainsString('classe', strtolower(implode(' ', $e->errors()['starts_at'])));
        }
    }

    public function test_report_averages_use_weights_and_coefficients_and_rank_ties_together(): void
    {
        $this->enter('tokoin');
        $class = $this->class('3ème A');
        $period = AcademicPeriod::where('position', 1)->first();
        $report = app(GradeBook::class)->classReport($class, $period, publishedOnly: true);

        // Recompute one pupil by hand.
        $student = $class->students()->first();
        $sum = 0;
        $coefficients = 0;
        foreach ($report['subjects'] as $id => $subject) {
            $grades = Grade::with('assessment')->where('student_id', $student->id)->whereNotNull('score')
                ->whereHas('assessment', fn ($query) => $query->where('teaching_assignment_id', $id)->where('academic_period_id', $period->id)->whereNotNull('published_at'))->get();
            if ($grades->isEmpty()) {
                continue;
            }
            $avg = round($grades->sum(fn ($g) => $g->score / $g->assessment->max_score * 20 * $g->assessment->weight) / $grades->sum(fn ($g) => $g->assessment->weight), 2);
            $this->assertEqualsWithDelta($avg, $report['students'][$student->id]['subjects'][$id], 0.001);
            $sum += $avg * $subject['coefficient'];
            $coefficients += $subject['coefficient'];
        }
        $this->assertEqualsWithDelta(round($sum / $coefficients, 2), $report['students'][$student->id]['average'], 0.001);

        $ranks = collect($report['students'])->sortBy('rank')->values();
        $this->assertSame(1, $ranks->first()['rank']);
        foreach ($ranks as $i => $row) {
            if ($i > 0 && $row['average'] === $ranks[$i - 1]['average']) {
                $this->assertSame($ranks[$i - 1]['rank'], $row['rank']);
            }
        }
    }

    public function test_unpublished_grades_stay_out_of_family_reports(): void
    {
        $this->enter('tokoin');
        $draft = Assessment::whereNull('published_at')->firstOrFail();
        $grade = $draft->grades()->first();
        $class = $draft->assignment->schoolClass;
        $period = $draft->period;

        $published = app(GradeBook::class)->classReport($class, $period, publishedOnly: true);
        $grade->update(['score' => $grade->score >= 10 ? 0 : 20]);
        $again = app(GradeBook::class)->classReport($class, $period, publishedOnly: true);

        $this->assertSame($published['students'][$grade->student_id]['average'], $again['students'][$grade->student_id]['average']);
    }

    public function test_a_grade_above_the_maximum_is_refused(): void
    {
        $this->enter('tokoin');
        $grade = Grade::first();

        $this->expectException(ValidationException::class);
        $grade->update(['score' => 25]);
    }

    public function test_an_absence_texts_the_family_once(): void
    {
        $this->enter('tokoin');
        $sms = app(SmsGateway::class);
        $this->assertInstanceOf(LogSmsGateway::class, $sms);
        $sms->sent = [];

        $student = $this->class('3ème A')->students()->first();
        $record = AttendanceRecord::updateOrCreate(
            ['student_id' => $student->id, 'date' => today()->toDateString(), 'timetable_slot_id' => null],
            ['school_class_id' => $student->currentEnrolment->school_class_id, 'status' => AttendanceStatus::Absent],
        );
        $count = count($sms->sent);
        $this->assertGreaterThanOrEqual(1, $count);
        $this->assertStringContainsString($student->first_name, end($sms->sent)['message']);

        $record->update(['reason' => 'Paludisme']);
        $this->assertCount($count, $sms->sent);
    }

    public function test_an_accepted_application_becomes_an_enrolled_pupil(): void
    {
        $this->enter('tokoin');
        $application = AdmissionApplication::where('status', AdmissionStatus::Accepted)->firstOrFail();
        $class = SchoolClass::where('level_id', $application->level_id)->first()
            ?? SchoolClass::create(['academic_year_id' => $application->academic_year_id, 'level_id' => $application->level_id, 'campus_id' => $this->class('3ème A')->campus_id, 'name' => '4ème A']);

        $student = app(AdmissionService::class)->enrol($application, $class);

        $this->assertSame($class->id, $student->currentEnrolment->school_class_id);
        $this->assertSame(AdmissionStatus::Enrolled, $application->fresh()->status);
        $this->assertSame($student->id, $application->fresh()->student_id);

        $this->expectException(ValidationException::class);
        app(AdmissionService::class)->enrol($application->fresh(), $class);
    }

    public function test_payments_update_the_balance_and_cannot_exceed_it(): void
    {
        $this->enter('tokoin');
        $this->actingAs($this->user('comptabilite@nanya.test'));
        $invoice = Invoice::whereColumn('paid', '<', 'total')->firstOrFail();
        $balance = $invoice->balance;

        $payment = app(BillingService::class)->recordPayment($invoice, 10000, PaymentMethod::MobileMoney, 'TMX123');

        $this->assertEqualsWithDelta($balance - 10000, $invoice->fresh()->balance, 0.01);
        $this->assertMatchesRegularExpression('/^REC-/', $payment->receipt_number);

        $this->expectException(ValidationException::class);
        app(BillingService::class)->recordPayment($invoice->fresh(), $invoice->fresh()->balance + 1, PaymentMethod::Cash);
    }

    public function test_changes_are_written_to_the_audit_log(): void
    {
        $this->enter('tokoin');
        $this->actingAs($this->user('secretariat@nanya.test'));
        $student = Student::first();

        $student->update(['birth_place' => 'Kpalimé']);

        $log = AuditLog::where('auditable_type', Student::class)->where('auditable_id', $student->id)->latest('id')->first();
        $this->assertSame('updated', $log->event);
        $this->assertSame($this->user('secretariat@nanya.test')->id, $log->user_id);
        $this->assertArrayHasKey('birth_place', $log->changes);
    }

    public function test_documents_render_as_pdf(): void
    {
        $this->enter('tokoin');
        $pdf = app(PdfDocuments::class);
        $class = $this->class('3ème A');

        foreach ([
            $pdf->reportCards($class, AcademicPeriod::where('position', 1)->first()),
            $pdf->certificate($class->students()->first()),
            $pdf->receipt(\App\Models\Payment::first()),
        ] as $document) {
            $this->assertStringStartsWith('%PDF', $document);
        }
    }
}
