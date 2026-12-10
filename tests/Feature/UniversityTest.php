<?php

namespace Tests\Feature;

use App\Enums\AdmissionStatus;
use App\Enums\BankSlipStatus;
use App\Filament\Pages\CollectionsReport;
use App\Filament\Pages\CoursesToday;
use App\Filament\Resources\AdmissionApplications\Pages\CreateAdmissionApplication;
use App\Filament\Resources\AdmissionApplications\Pages\ListAdmissionApplications;
use App\Filament\Resources\BankSlips\Pages\CreateBankSlip;
use App\Filament\Resources\BankSlips\Pages\ListBankSlips;
use App\Filament\Resources\BankStatementLines\Pages\ListBankStatementLines;
use App\Models\AdmissionApplication;
use App\Models\BankSlip;
use App\Models\BankStatementLine;
use App\Models\Invoice;
use App\Models\LectureCheck;
use App\Models\Payment;
use App\Models\SchoolClass;
use App\Models\Student;
use App\Models\TimetableSlot;
use App\Notifications\PaymentReceived;
use App\Services\Admissions\AdmissionService;
use App\Services\Billing\BankReconciliation;
use App\Services\Messaging\GuardianNotifier;
use App\Services\Messaging\SmsGateway;
use Filament\Facades\Filament;
use Illuminate\Http\UploadedFile;
use Illuminate\Validation\ValidationException;
use Livewire\Livewire;

/** What a university asked for: bank reconciliation, the day's courses, paper files, adult students. */
class UniversityTest extends SchoolTestCase
{
    private function signIn(string $email, string $slug = 'bujumbura'): void
    {
        $this->flushSession();
        $this->app['auth']->forgetGuards();
        $this->actingAs($this->user($email));
        Filament::setCurrentPanel('admin');
        Filament::setTenant($this->establishment($slug));
    }

    private function statement(): string
    {
        return file_get_contents(base_path('docs/exemples/releve-bancaire.csv'));
    }

    public function test_only_slips_found_on_the_statement_become_payments(): void
    {
        $this->enter('bujumbura');
        $this->assertSame(0, Payment::count());
        $bank = app(BankReconciliation::class);

        $this->assertSame(['added' => 4, 'known' => 0, 'errors' => []], $bank->import('Banque A', $this->statement()));
        $this->assertSame(['confirmed' => 2, 'flagged' => 2], $bank->match());

        $status = fn (string $key) => BankSlip::where('reference_key', $key)->first();
        $this->assertSame(BankSlipStatus::Confirmed, $status('BV202610481')->status);
        $this->assertStringContainsString('Montant différent', $status('BV202611877')->issue);
        $this->assertStringContainsString('Introuvable', $status('BV202699999')->issue);
        $this->assertSame(2, Payment::count());
        $this->assertEquals(300000, $status('BV202610481')->invoice->fresh()->paid);

        // The same file again changes nothing.
        $this->assertSame(['added' => 0, 'known' => 4, 'errors' => []], $bank->import('Banque A', $this->statement()));
        $bank->match();
        $this->assertSame(2, Payment::count());
    }

    public function test_a_slip_is_not_judged_before_a_statement_covers_it(): void
    {
        $this->enter('bujumbura');
        $this->assertSame(['confirmed' => 0, 'flagged' => 0], app(BankReconciliation::class)->match());
    }

    public function test_statement_formats(): void
    {
        $this->enter('bujumbura');
        $bank = app(BankReconciliation::class);

        $result = $bank->import('Banque B', "Montant,Libellé,Date,Référence\n\"1,250,000\",A,2026-10-01,X1\n\"300.000\",B,2026-10-02,X2\n\"450 000,50\",C,2026-10-03,X3\nabc,D,2026-10-04,X4\n");
        $this->assertSame(3, $result['added']);
        $this->assertSame(['Ligne 5 illisible'], $result['errors']);
        $this->assertEquals([1250000.0, 300000.0, 450000.5], BankStatementLine::orderBy('reference')->pluck('amount')->all());

        $this->expectException(ValidationException::class);
        $bank->import('Banque B', "a;b\n1;2\n");
    }

    public function test_the_cashier_records_slips_but_cannot_confirm_them(): void
    {
        $this->signIn('caisse.bujumbura@nanya.test');
        $invoice = Invoice::first();
        $form = ['invoice_id' => $invoice->id, 'bank' => 'Banque A', 'reference' => 'bv 777', 'amount' => 50000, 'paid_on' => today()->toDateString()];

        Livewire::test(CreateBankSlip::class)->fillForm($form)->call('create')->assertHasNoFormErrors();
        Livewire::test(CreateBankSlip::class)->fillForm(['reference' => 'BV-777'] + $form)->call('create')->assertHasFormErrors(['reference']);
        $this->assertSame(0, Payment::count());

        $slip = BankSlip::where('reference_key', 'BV777')->first();
        $this->assertSame($this->user('caisse.bujumbura@nanya.test')->id, $slip->recorded_by);
        Livewire::test(ListBankSlips::class)->assertTableActionHidden('reject', $slip);
        Livewire::test(ListBankStatementLines::class)->assertActionHidden('import');
    }

    public function test_accounting_imports_the_statement_and_assigns_a_deposit(): void
    {
        $this->signIn('comptabilite.bujumbura@nanya.test');

        Livewire::test(ListBankStatementLines::class)
            ->callAction('import', ['bank' => 'Banque A', 'file' => UploadedFile::fake()->createWithContent('releve.csv', $this->statement())])
            ->assertHasNoActionErrors();
        $this->assertSame(2, BankSlip::where('status', BankSlipStatus::Confirmed)->count());

        $free = BankStatementLine::where('reference_key', 'BV202610602')->firstOrFail();
        $invoice = Invoice::where('paid', 0)->first();
        Livewire::test(ListBankStatementLines::class)->callTableAction('assign', $free, ['invoice_id' => $invoice->id])->assertHasNoTableActionErrors();
        $this->assertEquals(150000, $invoice->fresh()->paid);

        $this->expectException(ValidationException::class);
        app(BankReconciliation::class)->assign($free, $invoice);
    }

    public function test_another_establishment_s_statement_never_confirms_a_slip(): void
    {
        $this->enter('tokoin');
        $bank = app(BankReconciliation::class);
        $bank->import('Banque A', $this->statement());
        $bank->match();

        $this->enter('bujumbura');
        $bank->match();
        $this->assertSame(0, BankSlip::where('status', BankSlipStatus::Confirmed)->count());
    }

    public function test_each_programme_has_its_own_fees(): void
    {
        $this->enter('bujumbura');
        $total = fn (string $class) => Invoice::whereHas('enrolment.schoolClass', fn ($query) => $query->where('name', $class))->first()->total;

        $this->assertEquals(500000, $total('L3 Droit privé'));
        $this->assertEquals(600000, $total('M1 Économie'));
    }

    public function test_the_university_writes_to_the_student_not_the_parents(): void
    {
        $this->enter('bujumbura');
        $student = Student::whereHas('guardians')->firstOrFail();
        $bank = app(BankReconciliation::class);
        $bank->import('Banque A', $this->statement());
        $bank->match();
        $sms = app(SmsGateway::class);
        $sms->sent = [];

        app(GuardianNotifier::class)->notify($student, new PaymentReceived(Payment::first()));

        $this->assertSame([$student->phone], array_column($sms->sent, 'to'));
    }

    public function test_an_incomplete_file_cannot_be_enrolled(): void
    {
        $this->signIn('direction.bujumbura@nanya.test');
        $application = AdmissionApplication::where('last_name', 'Irakoze')->firstOrFail();
        $class = SchoolClass::where('name', 'L3 Droit privé')->first();

        Livewire::test(ListAdmissionApplications::class)->assertTableActionHidden('enrol', $application);
        try {
            app(AdmissionService::class)->enrol($application, $class);
            $this->fail('Incomplete file accepted');
        } catch (ValidationException $e) {
            $this->assertStringContainsString('Dossier incomplet', $e->getMessage());
        }

        Livewire::test(ListAdmissionApplications::class)
            ->callTableAction('documents', $application, ['documents' => $application->missingDocuments()->pluck('id')->all()])
            ->assertHasNoTableActionErrors();
        $student = app(AdmissionService::class)->enrol($application->fresh(), $class);

        $this->assertSame(AdmissionStatus::Enrolled, $application->fresh()->status);
        $this->assertSame('+257 79 00 00 00', $student->phone);
        $this->assertCount(0, $student->guardians);
    }

    public function test_a_university_application_needs_no_parent(): void
    {
        $this->signIn('direction.bujumbura@nanya.test');
        $level = SchoolClass::where('name', 'L3 Droit privé')->value('level_id');

        Livewire::test(CreateAdmissionApplication::class)
            ->fillForm(['last_name' => 'Nahimana', 'first_name' => 'Eric', 'gender' => 'M', 'level_id' => $level, 'phone' => '+257 71 11 11 11'])
            ->call('create')->assertHasNoFormErrors();

        $this->assertTrue(AdmissionApplication::where('last_name', 'Nahimana')->exists());
    }

    public function test_the_day_s_courses_and_lecturer_presence(): void
    {
        $this->signIn('direction.bujumbura@nanya.test');
        $slot = TimetableSlot::first();
        $date = today()->subWeek()->startOfWeek()->addDays($slot->weekday - 1)->toDateString();

        $page = Livewire::test(CoursesToday::class)->set('date', $date)->assertSee($slot->assignment->subject->name);
        $page->call('check', $slot->id, 'absent')->call('check', $slot->id, 'late');
        $this->assertSame(['late'], LectureCheck::pluck('status')->all());

        $elsewhere = TimetableSlot::withoutGlobalScopes()->where('establishment_id', '!=', $slot->establishment_id)->where('weekday', $slot->weekday)->first();
        Livewire::test(CoursesToday::class)->set('date', $date)->call('check', $elsewhere->id, 'absent')->assertNotFound();
        $this->assertSame(1, LectureCheck::withoutGlobalScopes()->count());
    }

    public function test_the_monthly_report(): void
    {
        $this->signIn('comptabilite.bujumbura@nanya.test');
        $bank = app(BankReconciliation::class);
        $bank->import('Banque A', $this->statement());
        $bank->match();

        Livewire::test(CollectionsReport::class)->set('month', '2026-10')
            ->assertViewHas('total', fn ($total) => (float) $total === 500000.0)
            ->callAction('csv')->assertFileDownloaded();
        Livewire::test(CollectionsReport::class)->set('month', 'n’importe quoi')->assertOk();
    }

    public function test_new_pages_open(): void
    {
        $this->signIn('direction.bujumbura@nanya.test');
        foreach (['facultes', 'facultes/create', 'filieres', 'filieres/create', 'pieces-a-fournir', 'bordereaux', 'bordereaux/create', 'releves', 'cours-du-jour', 'etat-mensuel', 'frais/create', 'school-classes/create', 'enseignants', 'admissions'] as $path) {
            $this->get("/admin/bujumbura/{$path}")->assertOk();
        }
    }
}
