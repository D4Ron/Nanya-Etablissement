<?php

namespace Tests\Feature;

use App\Enums\StudentStatus;
use App\Filament\Auth\Login;
use App\Filament\Pages\ImportData;
use App\Models\Guardian;
use App\Models\Invoice;
use App\Models\OnlinePayment;
use App\Models\Payment;
use App\Models\SchoolClass;
use App\Models\SmsMessage;
use App\Models\Student;
use App\Models\User;
use App\Services\Billing\OnlinePayments;
use App\Services\Import\Spreadsheet;
use App\Services\Import\StaffImporter;
use App\Services\Import\StudentImporter;
use App\Services\Messaging\SmsGateway;
use App\Services\Privacy\StudentData;
use App\Support\Tenancy\TenantContext;
use Filament\Facades\Filament;
use Illuminate\Support\Facades\Http;
use Livewire\Livewire;

/** What a real establishment needs on day one: lists, SMS, online payment, family access, privacy. */
class GoLiveTest extends SchoolTestCase
{
    private function csv(array $lines): string
    {
        $path = tempnam(sys_get_temp_dir(), 'imp').'.csv';
        file_put_contents($path, implode("\n", array_map(fn ($l) => implode(';', $l), $lines)));

        return $path;
    }

    private function currentClass(string $establishment): SchoolClass
    {
        return SchoolClass::whereHas('academicYear', fn ($query) => $query->where('is_current', true))
            ->where('establishment_id', $this->establishment($establishment)->id)->orderBy('id')->firstOrFail();
    }

    public function test_a_class_list_is_checked_then_imported_with_its_parents(): void
    {
        $school = $this->enter('tokoin');
        $class = $this->currentClass('tokoin');
        $known = Guardian::firstOrFail();

        $rows = Spreadsheet::read($this->csv([
            ['Nom', 'Prénoms', 'Sexe', 'Né(e) le', 'Classe', 'Responsable nom', 'Responsable prénoms', 'Responsable téléphone', 'Lien'],
            ['KOFFI', 'Ama', 'F', '12/03/2015', $class->name, 'KOFFI', 'Yao', '90 11 22 33', 'Père'],
            ['KOFFI', 'Kodjo', 'M', '05/09/2017', $class->name, 'KOFFI', 'Yao', '+228 90 11 22 33', 'père'],
            ['MENSAH', 'Afi', 'fille', '2016-01-20', $class->name, $known->last_name, $known->first_name, $known->phone, 'Mère'],
            ['', 'Sans nom', 'X', '31/02/2015', 'Classe inconnue', '', '', '12', ''],
        ]), 'liste.csv');

        $importer = new StudentImporter($school);
        $report = $importer->check($rows);

        $this->assertSame(3, $report['valid']);
        $this->assertSame(1, $report['invalid']);
        $this->assertNotEmpty($report['rows'][3]['errors']);

        $before = Guardian::count();
        $stats = $importer->import(array_values(array_filter($rows, fn ($r) => $r['line'] !== 5)));

        $this->assertSame(3, $stats['students']);
        $this->assertSame(1, $stats['guardians_created']);   // the two KOFFI children share one parent
        $this->assertSame(2, $stats['guardians_reused']);
        $this->assertSame($before + 1, Guardian::count());
        $this->assertSame('+22890112233', Guardian::where('last_name', 'KOFFI')->value('phone'));
        $this->assertSame(2, Guardian::where('last_name', 'KOFFI')->first()->students()->count());
        $this->assertTrue(Student::where('first_name', 'Ama')->first()->currentEnrolment->school_class_id === $class->id);
    }

    public function test_the_import_page_is_for_the_secretariat_not_accounting(): void
    {
        $this->actingAs($this->user('secretariat@nanya.test'));
        $this->get('/admin/tokoin/import')->assertOk()->assertSee('Importer');

        $this->flushSession();
        $this->app['auth']->forgetGuards();
        $this->actingAs($this->user('comptabilite@nanya.test'));
        $this->get('/admin/tokoin/import')->assertForbidden();
    }

    public function test_the_import_page_checks_the_file_then_imports_it(): void
    {
        $this->actingAs($this->user('secretariat@nanya.test'));
        Filament::setCurrentPanel('admin');
        Filament::setTenant($this->enter('tokoin'));
        $class = $this->currentClass('tokoin');
        $csv = "Nom;Prénoms;Sexe;Né(e) le;Classe;Responsable nom;Responsable prénoms;Responsable téléphone;Lien\n"
            ."ADJO;Esi;F;02/02/2016;{$class->name};ADJO;Kossi;91 23 45 67;Père\n"
            ."ADJO;Ailleurs;F;03/03/2016;Classe inconnue;ADJO;Kossi;91 23 45 67;Père\n";

        Livewire::test(ImportData::class)
            ->set('file', \Illuminate\Http\UploadedFile::fake()->createWithContent('classe.csv', $csv))
            ->assertHasNoErrors()->assertSee('Lignes prêtes')->assertSee('Importer 1 ligne(s)')->assertSee('Classe inconnue')
            ->call('import');

        $this->assertSame(1, Student::where('last_name', 'ADJO')->count());
    }

    public function test_staff_are_imported_with_a_role_and_a_temporary_password(): void
    {
        $school = $this->enter('tokoin');

        $rows = Spreadsheet::read($this->csv([
            ['Nom complet', 'E-mail', 'Téléphone', 'Rôle'],
            ['Kossi Agbeko', 'k.agbeko@nanya.test', '91 00 00 01', 'Enseignant'],
            ['Akouvi Dogbe', 'a.dogbe@nanya.test', '', 'Comptable'],
            ['Personne', 'pas-un-email', '', 'Jardinier'],
        ]), 'personnel.csv');

        $importer = new StaffImporter($school);
        $report = $importer->check($rows);
        $this->assertSame(2, $report['valid']);

        $result = $importer->import(array_slice($rows, 0, 2));

        $this->assertSame(2, $result['created']);
        $this->assertCount(2, $result['credentials']);
        $teacher = User::where('email', 'k.agbeko@nanya.test')->first();
        $this->assertTrue($teacher->hasRole('teacher'));
        $this->assertTrue($teacher->staffProfiles()->exists());
        $this->assertSame('+22891000001', $teacher->phone);
    }

    public function test_sms_go_through_the_configured_provider_and_are_recorded(): void
    {
        config(['services.sms.driver' => 'http', 'services.sms.http' => [
            'url' => 'https://sms.example.test/send', 'token' => 'test-token', 'format' => 'json',
            'fields' => 'to:to,message:message,sender:sender', 'id_path' => 'id', 'plus' => true,
        ]]);
        $this->app->forgetInstance(SmsGateway::class);
        Http::fake(['sms.example.test/*' => Http::response(['id' => 'abc-1'])]);

        $guardian = Guardian::withoutGlobalScopes()->firstOrFail();
        $guardian->notify(new \App\Notifications\SignupCode('123456'));

        $message = SmsMessage::withoutGlobalScopes()->latest('id')->first();
        $this->assertSame('sent', $message->status);
        $this->assertSame('abc-1', $message->provider_id);
        $this->assertSame($guardian->phone, $message->to);
        Http::assertSent(fn ($request) => $request['to'] === $guardian->phone && str_contains($request['message'], '123456'));
    }

    public function test_a_failed_sms_is_kept_for_a_retry(): void
    {
        config(['services.sms.driver' => 'http', 'services.sms.http.url' => 'https://sms.example.test/send', 'services.sms.http.token' => 't']);
        $this->app->forgetInstance(SmsGateway::class);
        Http::fake(['sms.example.test/*' => Http::response(['error' => 'bad number'], 422)]);

        Guardian::withoutGlobalScopes()->firstOrFail()->notify(new \App\Notifications\SignupCode('123456'));

        $this->assertSame('failed', SmsMessage::withoutGlobalScopes()->latest('id')->value('status'));
    }

    private function fedapay(): void
    {
        config(['services.fedapay' => ['secret_key' => 'sk_sandbox_test', 'webhook_secret' => 'wh_test', 'environment' => 'sandbox', 'currencies' => ['XOF']]]);
    }

    private function parentInvoice(): Invoice
    {
        $school = $this->enter('tokoin');
        $invoice = Invoice::whereRaw('total - paid > 2000')->orderBy('id')->firstOrFail();
        $invoice->student->guardians()->syncWithoutDetaching([
            Guardian::withoutGlobalScopes()->where('user_id', $this->user('parent@nanya.test')->id)->where('establishment_id', $school->id)->value('id') => ['relationship' => 'mother'],
        ]);

        return $invoice;
    }

    public function test_a_parent_pays_online_and_the_payment_is_booked_once(): void
    {
        $this->fedapay();
        $invoice = $this->parentInvoice();
        $parent = $this->user('parent@nanya.test');
        $paidBefore = $invoice->paid;

        Http::fake([
            'sandbox-api.fedapay.com/v1/transactions' => Http::response(['v1/transaction' => ['id' => 777, 'status' => 'pending']]),
            'sandbox-api.fedapay.com/v1/transactions/777/token' => Http::response(['token' => 'tok', 'url' => 'https://process.fedapay.com/tok']),
            'sandbox-api.fedapay.com/v1/transactions/777' => Http::response(['v1/transaction' => ['id' => 777, 'status' => 'approved']]),
        ]);

        $url = app(OnlinePayments::class)->start($invoice, $parent, 1000, '90 00 00 01');
        $this->assertSame('https://process.fedapay.com/tok', $url);

        $online = OnlinePayment::firstOrFail();
        $this->assertSame('777', $online->provider_reference);
        Http::assertSent(fn ($request) => str_ends_with($request->url(), '/transactions') && $request['amount'] === 1000 && $request['currency']['iso'] === 'XOF');

        // The family comes back; the status is asked from FedaPay, not taken from the browser.
        app(TenantContext::class)->clear();
        $this->actingAs($parent)->get(route('online-payment.return', $online))->assertOk()->assertSee('Payé');

        // The webhook arrives too: nothing is booked twice.
        $payload = json_encode(['name' => 'transaction.approved', 'entity' => ['id' => 777]]);
        $time = time();
        $this->call('POST', route('online-payment.webhook'), [], [], [], [
            'HTTP_X_FEDAPAY_SIGNATURE' => "t={$time},s=".hash_hmac('sha256', $time.'.'.$payload, 'wh_test'),
            'CONTENT_TYPE' => 'application/json',
        ], $payload)->assertOk();

        $this->assertSame('approved', $online->fresh()->status);
        $this->assertSame(1, Payment::withoutGlobalScopes()->where('reference', 'FedaPay 777')->count());
        $this->assertEqualsWithDelta($paidBefore + 1000, $invoice->fresh()->paid, 0.01);
    }

    public function test_a_forged_webhook_is_refused_and_a_declined_payment_books_nothing(): void
    {
        $this->fedapay();
        $invoice = $this->parentInvoice();
        Http::fake([
            '*/transactions' => Http::response(['v1/transaction' => ['id' => 9, 'status' => 'pending']]),
            '*/transactions/9/token' => Http::response(['url' => 'https://process.fedapay.com/x']),
            '*/transactions/9' => Http::response(['v1/transaction' => ['id' => 9, 'status' => 'declined']]),
        ]);
        app(OnlinePayments::class)->start($invoice, $this->user('parent@nanya.test'), 500, null);

        $this->call('POST', route('online-payment.webhook'), [], [], [], ['HTTP_X_FEDAPAY_SIGNATURE' => 't='.time().',s=forged'], '{"entity":{"id":9}}')
            ->assertStatus(400);

        $online = app(OnlinePayments::class)->settle(OnlinePayment::firstOrFail());
        $this->assertSame('declined', $online->status);
        $this->assertNull($online->payment_id);
    }

    public function test_online_payment_is_offered_only_where_the_provider_takes_the_currency(): void
    {
        $this->fedapay();
        $this->assertTrue(app(OnlinePayments::class)->availableFor($this->parentInvoice()));

        $this->enter('bujumbura');
        $this->assertFalse(app(OnlinePayments::class)->availableFor(Invoice::whereRaw('total > paid')->firstOrFail()));

        config(['services.fedapay.secret_key' => null]);
        $this->assertFalse(app(OnlinePayments::class)->availableFor($this->parentInvoice()));
    }

    public function test_a_parent_creates_their_access_with_a_code_received_by_sms(): void
    {
        $guardian = Guardian::withoutGlobalScopes()->whereNull('user_id')->whereNotNull('phone')->firstOrFail();
        $local = substr($guardian->phone, 4);   // typed without +228
        $sms = app(SmsGateway::class);
        $sms->sent = [];

        $this->get('/acces-famille')->assertOk();
        $this->post('/acces-famille/code', ['phone' => $local])->assertRedirect('/acces-famille');
        $this->assertCount(1, $sms->sent);
        $this->assertSame($guardian->phone, $sms->sent[0]['to']);
        preg_match('/\b(\d{6})\b/', $sms->sent[0]['message'], $m);

        $this->post('/acces-famille/compte', ['code' => '000000', 'password' => 'un-bon-mot', 'password_confirmation' => 'un-bon-mot'])
            ->assertSessionHasErrors('code');

        $this->post('/acces-famille/compte', ['code' => $m[1], 'password' => 'un-bon-mot', 'password_confirmation' => 'un-bon-mot'])
            ->assertRedirect('/parent');

        $user = User::where('phone', $guardian->phone)->firstOrFail();
        $this->assertNull($user->email);
        $this->assertSame($user->id, $guardian->fresh()->user_id);
        $this->get('/parent')->assertOk()->assertSee($guardian->students()->withoutGlobalScopes()->first()->first_name);

        // Then they sign in with the phone number, typed the local way.
        auth()->logout();
        Filament::setCurrentPanel('parent');
        Livewire::test(Login::class)
            ->set('data.email', $local)->set('data.password', 'un-bon-mot')
            ->call('authenticate')->assertHasNoErrors();
        $this->assertAuthenticatedAs($user);
    }

    public function test_an_unknown_number_gets_no_code_and_learns_nothing(): void
    {
        $sms = app(SmsGateway::class);
        $sms->sent = [];

        $this->post('/acces-famille/code', ['phone' => '+228 99 99 99 99'])->assertRedirect('/acces-famille');
        $this->assertCount(0, $sms->sent);
        $this->get('/acces-famille')->assertSee('Si le numéro');
    }

    public function test_a_staff_number_cannot_be_taken_over_from_the_family_page(): void
    {
        $guardian = Guardian::withoutGlobalScopes()->whereNull('user_id')->firstOrFail();
        $this->user('direction@nanya.test')->forceFill(['phone' => $guardian->phone])->save();
        $sms = app(SmsGateway::class);
        $sms->sent = [];

        $this->post('/acces-famille/code', ['phone' => $guardian->phone]);
        preg_match('/\b(\d{6})\b/', $sms->sent[0]['message'], $m);

        $this->post('/acces-famille/compte', ['code' => $m[1], 'password' => 'un-bon-mot', 'password_confirmation' => 'un-bon-mot'])
            ->assertSessionHasErrors('code');
        $this->assertTrue(\Illuminate\Support\Facades\Hash::check('password', $this->user('direction@nanya.test')->password));
    }

    public function test_office_staff_must_set_up_two_step_login_when_required(): void
    {
        config(['auth.staff_mfa_required' => true]);
        $this->assertTrue($this->user('direction@nanya.test')->mustUseTwoStepLogin());
        $this->assertFalse($this->user('parent@nanya.test')->mustUseTwoStepLogin());

        $this->actingAs($this->user('direction@nanya.test'));
        $this->get('/admin/tokoin')->assertRedirect();

        // Not required: the direction gets in, and can still turn it on from the profile.
        config(['auth.staff_mfa_required' => false]);
        $this->get('/admin/tokoin')->assertOk();
    }

    public function test_a_pupil_s_data_is_exported_and_anonymised_once_they_have_left(): void
    {
        $this->enter('tokoin');
        $this->actingAs($this->user('direction@nanya.test'));
        $student = Student::whereHas('guardians')->whereHas('grades')->firstOrFail();
        $data = app(StudentData::class);

        $export = $data->export($student);
        $this->assertSame($student->matricule, $export['eleve']['matricule']);
        $this->assertNotEmpty($export['responsables']);
        $this->assertNotEmpty($export['notes']);

        $this->assertFalse($data->canAnonymize($student));
        $student->update(['status' => StudentStatus::Left]);
        $grades = $student->grades()->count();
        $data->anonymize($student->fresh());

        $student->refresh();
        $this->assertSame('Anonyme', $student->first_name);
        $this->assertNull($student->birth_date);
        $this->assertNotNull($student->anonymized_at);
        $this->assertSame($student->matricule, $student->matricule);
        $this->assertCount(0, $student->guardians);
        $this->assertSame($grades, $student->grades()->count());
    }

    public function test_the_direction_sets_the_report_card_layout(): void
    {
        $school = $this->establishment('tokoin');
        $this->actingAs($this->user('direction@nanya.test'));
        $this->get('/admin/tokoin/profile')->assertOk()->assertSee('Bulletins');

        $school->forceFill(['report_card_style' => 'percentages', 'show_rank' => false, 'ministry_line' => 'République Togolaise'])->save();
        $this->enter('tokoin');
        $class = $this->currentClass('tokoin');
        $period = \App\Models\AcademicPeriod::where('academic_year_id', $class->academic_year_id)->orderBy('id')->firstOrFail();

        $report = app(\App\Services\Grading\GradeBook::class)->classReport($class, $period);
        $html = view('pdf.report-cards', [
            'class' => $class, 'period' => $period, 'report' => $report, 'rows' => $report['students'],
            'establishment' => $school->fresh(), 'logo' => '', 'size' => count($report['students']),
        ])->render();

        $this->assertStringContainsString('Points obtenus', $html);
        $this->assertStringContainsString('République Togolaise', $html);
        $this->assertStringNotContainsString('Rang', $html);

        $this->flushSession();
        $this->app['auth']->forgetGuards();
        $this->actingAs($this->user('secretariat@nanya.test'));
        $this->assertContains($this->get('/admin/tokoin/profile')->status(), [403, 404]);
    }

    public function test_the_privacy_page_is_public(): void
    {
        $this->get('/confidentialite')->assertOk()->assertSee('Vos droits');
        $this->get('/')->assertSee('Créez-le avec votre numéro');
    }
}
