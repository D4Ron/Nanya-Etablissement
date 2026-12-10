<?php

namespace Tests\Feature;

use App\Enums\AdmissionStatus;
use App\Enums\AttendanceStatus;
use App\Enums\PaymentMethod;
use App\Enums\YearDecisionType;
use App\Filament\Pages\Timetable;
use App\Filament\Parent\Pages\MyChildren;
use App\Filament\Resources\AdmissionApplications\Pages\CreateAdmissionApplication;
use App\Filament\Resources\AdmissionApplications\Pages\ListAdmissionApplications;
use App\Filament\Resources\AttendanceRecords\Pages\ListAttendanceRecords;
use App\Filament\Resources\AuditLogs\Pages\ListAuditLogs;
use App\Filament\Resources\FeeItems\Pages\CreateFeeItem;
use App\Filament\Resources\Invoices\Pages\ListInvoices;
use App\Filament\Resources\Invoices\Pages\ViewInvoice;
use App\Filament\Resources\SchoolClasses\Pages\ListSchoolClasses;
use App\Filament\Resources\Students\Pages\ListStudents;
use App\Filament\Resources\Students\Pages\ViewStudent;
use App\Filament\Resources\Students\RelationManagers\SkillRecordsRelationManager;
use App\Filament\Resources\TimetableSlots\Pages\CreateTimetableSlot;
use App\Filament\Resources\YearDecisions\Pages\ListYearDecisions;
use App\Filament\Teacher\Resources\Assessments\Pages\CreateAssessment;
use App\Filament\Teacher\Resources\Assessments\Pages\ListAssessments;
use App\Filament\Teacher\Resources\LessonLogs\Pages\CreateLessonLog;
use App\Models\AdmissionApplication;
use App\Models\Assessment;
use App\Models\AttendanceRecord;
use App\Models\AuditLog;
use App\Models\Enrolment;
use App\Models\FeeItem;
use App\Models\Invoice;
use App\Models\LessonLog;
use App\Models\Payment;
use App\Models\SchoolClass;
use App\Models\Student;
use App\Models\TeachingAssignment;
use App\Models\TimetableSlot;
use App\Models\YearDecision;
use Filament\Facades\Filament;
use Livewire\Livewire;

/** Runs the buttons themselves: rendering a page does not prove its actions work. */
class ActionsTest extends SchoolTestCase
{
    private function signIn(string $email, string $panel = 'admin'): void
    {
        $this->actingAs($this->user($email));
        Filament::setCurrentPanel($panel);
        if ($panel !== 'parent') {
            Filament::setTenant($this->establishment('tokoin'));
        }
    }

    public function test_cashing_a_payment(): void
    {
        $this->signIn('comptabilite@nanya.test');
        $invoice = Invoice::whereColumn('paid', '<', 'total')->firstOrFail();

        Livewire::test(ListInvoices::class)->set('tableRecordsPerPage', 'all')
            ->callTableAction('pay', $invoice, ['amount' => 5000, 'method' => PaymentMethod::MobileMoney->value, 'reference' => 'TMX9', 'paid_on' => today()->toDateString()])
            ->assertHasNoTableActionErrors();
        Livewire::test(ListInvoices::class)->set('tableRecordsPerPage', 'all')
            ->callTableAction('pay', $invoice, ['amount' => 99999999, 'method' => PaymentMethod::Cash->value, 'paid_on' => today()->toDateString()])
            ->assertHasTableActionErrors(['amount']);
        Livewire::test(ListInvoices::class)->set('tableRecordsPerPage', 'all')
            ->callTableAction('pay', $invoice, ['amount' => 1000, 'method' => PaymentMethod::Cheque->value, 'reference' => null, 'paid_on' => today()->toDateString()])
            ->assertHasTableActionErrors(['reference']);

        $this->assertEqualsWithDelta($invoice->paid + 5000, $invoice->fresh()->paid, 0.01);

        Livewire::test(ViewInvoice::class, ['record' => $invoice->id])->assertOk()
            ->callAction('pay', ['amount' => 2000, 'method' => PaymentMethod::Cash->value, 'paid_on' => today()->toDateString()])
            ->assertHasNoActionErrors();
    }

    public function test_generating_the_missing_invoices(): void
    {
        $this->signIn('comptabilite@nanya.test');
        Invoice::first()->delete();

        Livewire::test(ListInvoices::class)->callAction('generate')->assertHasNoActionErrors();

        $this->assertSame(Enrolment::where('status', 'active')->count(), Invoice::count());
    }

    public function test_invoice_filters(): void
    {
        $this->signIn('comptabilite@nanya.test');
        $late = Invoice::with('lines')->get()->filter(fn ($i) => $i->overdueAt() > 0);

        Livewire::test(ListInvoices::class)->set('tableRecordsPerPage', 'all')
            ->filterTable('overdue')->assertCanSeeTableRecords($late)->assertCountTableRecords($late->count());
    }

    public function test_admission_steps_up_to_enrolment(): void
    {
        $this->signIn('secretariat@nanya.test');
        $application = AdmissionApplication::where('status', AdmissionStatus::UnderReview)->firstOrFail();

        Livewire::test(ListAdmissionApplications::class)
            ->callTableAction('to_accepted', $application)
            ->callTableAction('enrol', $application->fresh(), ['school_class_id' => SchoolClass::where('name', '3ème A')->value('id')])
            ->assertHasNoTableActionErrors();

        $this->assertSame(AdmissionStatus::Enrolled, $application->fresh()->status);

        Livewire::test(CreateAdmissionApplication::class)->fillForm([
            'last_name' => 'Test', 'first_name' => 'Ayélé', 'gender' => 'F', 'level_id' => $application->level_id,
            'guardian_name' => 'Koffi Test', 'guardian_phone' => '+228 90 00 00 00',
        ])->call('create')->assertHasNoFormErrors();
    }

    public function test_entering_then_publishing_grades(): void
    {
        $this->signIn('k.amouzou@nanya.test', 'teacher');
        $assessment = Assessment::whereNull('published_at')
            ->whereHas('assignment.teacher.user', fn ($query) => $query->where('email', 'k.amouzou@nanya.test'))->firstOrFail();
        $student = $assessment->assignment->schoolClass->students()->first();

        Livewire::test(ListAssessments::class)->set('tableRecordsPerPage', 'all')
            ->mountTableAction('enterGrades', $assessment)
            ->set("mountedActions.0.data.scores.{$student->id}", 13.5)
            ->callMountedTableAction()->assertHasNoTableActionErrors()
            ->callTableAction('publishGrades', $assessment)->assertHasNoTableActionErrors();

        $this->assertEquals(13.5, $assessment->grades()->where('student_id', $student->id)->value('score'));
        $this->assertTrue($assessment->fresh()->isPublished());
    }

    public function test_a_teacher_writes_a_lesson_and_an_assessment_only_for_their_courses(): void
    {
        $this->signIn('k.amouzou@nanya.test', 'teacher');
        $isMine = fn ($query) => $query->where('email', 'k.amouzou@nanya.test');
        $mine = TeachingAssignment::whereHas('teacher.user', $isMine)->first();
        $other = TeachingAssignment::whereDoesntHave('teacher.user', $isMine)->first();

        Livewire::test(CreateLessonLog::class)
            ->fillForm(['teaching_assignment_id' => $mine->id, 'title' => 'Les vecteurs', 'homework' => 'Ex. 4', 'homework_due_on' => today()->addDay()->toDateString()])
            ->call('create')->assertHasNoFormErrors();
        $this->assertSame($this->user('k.amouzou@nanya.test')->id, LessonLog::where('title', 'Les vecteurs')->value('author_id'));

        Livewire::test(CreateAssessment::class)->fillForm(['teaching_assignment_id' => $mine->id, 'title' => 'Interro'])->call('create')->assertHasNoFormErrors();
        Livewire::test(CreateLessonLog::class)->fillForm(['teaching_assignment_id' => $other->id, 'title' => 'Non'])->call('create');
        $this->assertFalse(LessonLog::where('title', 'Non')->exists());
    }

    public function test_class_report_cards_and_year_decisions(): void
    {
        $this->signIn('direction@nanya.test');
        $class = SchoolClass::where('name', '3ème A')->first();

        Livewire::test(ListSchoolClasses::class)
            ->callTableAction('reportCards', $class)->assertHasNoTableActionErrors()->assertFileDownloaded()
            ->callTableAction('decisions', $class)->assertHasNoTableActionErrors();
        $this->assertSame($class->students()->count(), YearDecision::count());

        // The council's own decision survives a recalculation.
        $decision = YearDecision::where('decision', '!=', YearDecisionType::Repeat)->firstOrFail();
        Livewire::test(ListYearDecisions::class)->callTableAction('edit', $decision, ['decision' => YearDecisionType::Repeat->value])->assertHasNoTableActionErrors();
        Livewire::test(ListSchoolClasses::class)->callTableAction('decisions', $class);
        $this->assertSame(YearDecisionType::Repeat, $decision->fresh()->decision);
    }

    public function test_pupil_documents_export_and_skills(): void
    {
        $this->signIn('direction@nanya.test');
        $student = Student::where('first_name', 'Akossiwa')->first();

        Livewire::test(ViewStudent::class, ['record' => $student->id])->callAction('certificate')->assertFileDownloaded();
        Livewire::test(ViewStudent::class, ['record' => $student->id])->callAction('reportCard')->assertFileDownloaded();
        Livewire::test(ListStudents::class)->callAction('export')->assertFileDownloaded();

        $child = Student::where('first_name', 'Essi')->first();
        $this->assertTrue(SkillRecordsRelationManager::canViewForRecord($child, ViewStudent::class));
        $this->assertFalse(SkillRecordsRelationManager::canViewForRecord($student, ViewStudent::class));
    }

    public function test_justifying_an_absence(): void
    {
        $this->signIn('secretariat@nanya.test');
        $absence = AttendanceRecord::where('status', AttendanceStatus::Absent)->where('is_justified', false)->firstOrFail();

        Livewire::test(ListAttendanceRecords::class)->set('tableRecordsPerPage', 'all')
            ->callTableAction('justify', $absence, ['reason' => 'Paludisme'])->assertHasNoTableActionErrors();

        $this->assertSame(AttendanceStatus::Excused, $absence->fresh()->status);
    }

    public function test_fees_and_timetable_forms(): void
    {
        $this->signIn('direction@nanya.test');

        Livewire::test(CreateFeeItem::class)->fillForm(['name' => 'Cantine', 'amount' => 12000])->call('create')->assertHasNoFormErrors();
        $this->assertTrue(FeeItem::where('name', 'Cantine')->exists());

        $course = TeachingAssignment::first();
        $form = ['teaching_assignment_id' => $course->id, 'weekday' => 6, 'starts_at' => '08:00', 'ends_at' => '09:00'];
        Livewire::test(CreateTimetableSlot::class)->fillForm($form)->call('create')->assertHasNoErrors();
        $slots = TimetableSlot::count();
        Livewire::test(CreateTimetableSlot::class)->fillForm($form)->call('create')->assertHasErrors();
        $this->assertSame($slots, TimetableSlot::count());

        Livewire::test(Timetable::class)->set('teacherId', $course->staff_profile_id)->assertOk()->set('teacherId', '')->assertOk();
    }

    public function test_the_audit_log_opens_an_entry(): void
    {
        $this->signIn('direction@nanya.test');
        Student::first()->update(['birth_place' => 'Kara']);

        Livewire::test(ListAuditLogs::class)->mountTableAction('view', AuditLog::latest('id')->first())->assertMountedActionModalSee('Kara');
    }

    public function test_a_parent_downloads_their_documents_but_not_another_family_s_receipt(): void
    {
        $this->signIn('parent@nanya.test', 'parent');
        $mine = Student::withoutGlobalScopes()->where('first_name', 'Akossiwa')->first();
        $period = \App\Models\AcademicPeriod::where('establishment_id', $mine->establishment_id)->where('position', 1)->value('id');

        $page = Livewire::test(MyChildren::class)->set('childId', $mine->id);
        $page->callAction('reportCard', ['period' => $period])->assertFileDownloaded();

        $own = Payment::whereHas('invoice', fn ($query) => $query->where('student_id', $mine->id))->firstOrFail();
        Livewire::test(MyChildren::class)->set('childId', $mine->id)->call('downloadReceipt', $own->id)->assertFileDownloaded();

        $other = Payment::whereHas('invoice', fn ($query) => $query->where('student_id', '!=', $mine->id))->latest('id')->first();
        $refused = Livewire::test(MyChildren::class)->set('childId', $mine->id)->call('downloadReceipt', $other->id);
        $refused->assertNotFound();
        $this->assertArrayNotHasKey('download', $refused->effects ?? []);
    }
}
