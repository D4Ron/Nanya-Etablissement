<?php

namespace Tests\Feature;

use App\Filament\Resources\SchoolClasses\Pages\ListSchoolClasses;
use App\Filament\Resources\Students\Pages\CreateStudent;
use App\Filament\Resources\Students\Pages\ListStudents;
use App\Filament\Resources\Students\Pages\ViewStudent;
use App\Filament\Resources\Students\RelationManagers\AuthorizedPickupsRelationManager;
use App\Filament\Resources\Students\RelationManagers\EnrolmentsRelationManager;
use App\Filament\Resources\Students\RelationManagers\GuardiansRelationManager;
use App\Models\SchoolClass;
use App\Models\Student;
use Filament\Facades\Filament;
use Livewire\Livewire;

class BackOfficeAccessTest extends SchoolTestCase
{
    private function signIn(string $email, string $slug): void
    {
        // A new user per sign-in: drop the previous session (AuthenticateSession checks it).
        $this->flushSession();
        $this->app['auth']->forgetGuards();
        $this->actingAs($this->user($email));
        Filament::setCurrentPanel('admin');
        Filament::setTenant($this->establishment($slug));
    }

    public function test_every_back_office_page_renders_for_the_director(): void
    {
        $this->actingAs($this->user('direction@nanya.test'));

        foreach (['', '/campuses', '/academic-years', '/cycles', '/rooms', '/school-classes', '/students', '/students/create', '/guardians',
            '/matieres', '/matieres/create', '/enseignants', '/enseignants/create', '/creneaux', '/creneaux/create', '/emplois-du-temps',
            '/cahier-de-texte', '/cahier-de-texte/create', '/evaluations', '/evaluations/create', '/decisions', '/presences',
            '/admissions', '/admissions/create', '/frais', '/frais/create', '/factures', '/journal'] as $path) {
            $this->get("/admin/tokoin{$path}")->assertOk();
        }

        $student = $this->enter('tokoin')->students()->first();
        $this->get("/admin/tokoin/students/{$student->id}")->assertOk()->assertSee($student->matricule);
    }

    public function test_staff_cannot_open_another_establishment(): void
    {
        $this->actingAs($this->user('direction@nanya.test'));

        $this->get('/admin/bujumbura/students')->assertNotFound();
    }

    public function test_a_student_of_another_establishment_is_not_reachable_by_url(): void
    {
        $this->enter('bujumbura');
        $foreign = Student::first();
        $this->actingAs($this->user('admin@nanya.test'));

        // Even the group admin, working in Tokoin, cannot reach it through Tokoin's URL.
        $this->get("/admin/tokoin/students/{$foreign->id}")->assertNotFound();
    }

    public function test_the_student_list_shows_only_this_establishments_students(): void
    {
        $this->signIn('secretariat@nanya.test', 'tokoin');

        $mine = Student::all();
        $this->enter('bujumbura');
        $theirs = Student::all();
        $this->enter('tokoin');

        Livewire::test(ListStudents::class)
            ->set('tableRecordsPerPage', 'all')
            ->assertCanSeeTableRecords($mine)
            ->assertCanNotSeeTableRecords($theirs);
    }

    public function test_permissions_are_per_establishment_and_per_role(): void
    {
        $this->signIn('secretariat@nanya.test', 'tokoin');
        $this->get('/admin/tokoin/students/create')->assertOk();
        $this->get('/admin/tokoin/campuses/create')->assertForbidden();

        $this->signIn('comptabilite@nanya.test', 'tokoin');
        $this->get('/admin/tokoin/students')->assertOk();
        $this->get('/admin/tokoin/students/create')->assertForbidden();

        // A director in Bujumbura has no rights in Tokoin.
        $this->flushSession();
        $this->actingAs($this->user('direction.bujumbura@nanya.test'));
        $this->get('/admin/tokoin')->assertNotFound();
        $this->get('/admin/bujumbura/campuses/create')->assertOk();
    }

    public function test_creating_a_student_issues_a_matricule_and_enrols_them(): void
    {
        $this->signIn('secretariat@nanya.test', 'tokoin');
        $class = SchoolClass::where('name', '3ème A')->firstOrFail();

        Livewire::test(CreateStudent::class)
            ->fillForm([
                'last_name' => 'MENSAH',
                'first_name' => 'Akosua',
                'gender' => 'F',
                'school_class_id' => $class->id,
            ])
            ->call('create')
            ->assertHasNoFormErrors();

        $student = Student::where('last_name', 'MENSAH')->firstOrFail();
        $this->assertMatchesRegularExpression('/^NY-\d{2}-\d{5}$/', $student->matricule);
        $this->assertSame($class->id, $student->currentEnrolment->school_class_id);
    }

    public function test_a_full_class_is_refused_in_the_form(): void
    {
        $this->signIn('secretariat@nanya.test', 'tokoin');
        $class = SchoolClass::where('name', '3ème A')->firstOrFail();
        $class->update(['capacity' => $class->activeEnrolments()->count()]);

        Livewire::test(CreateStudent::class)
            ->fillForm(['last_name' => 'PLEIN', 'first_name' => 'Kofi', 'gender' => 'M', 'school_class_id' => $class->id])
            ->call('create')
            ->assertHasFormErrors(['school_class_id']);

        $this->assertFalse(Student::where('last_name', 'PLEIN')->exists());
    }

    public function test_student_file_tabs_render(): void
    {
        $this->signIn('secretariat@nanya.test', 'tokoin');
        $student = Student::has('guardians')->firstOrFail();

        foreach ([GuardiansRelationManager::class, EnrolmentsRelationManager::class, AuthorizedPickupsRelationManager::class] as $manager) {
            Livewire::test($manager, ['ownerRecord' => $student, 'pageClass' => ViewStudent::class])->assertOk();
        }

        Livewire::test(GuardiansRelationManager::class, ['ownerRecord' => $student, 'pageClass' => ViewStudent::class])
            ->assertCanSeeTableRecords($student->guardians);
    }

    public function test_accountant_sees_classes_but_not_campuses(): void
    {
        $this->signIn('comptabilite@nanya.test', 'tokoin');
        Livewire::test(ListSchoolClasses::class)->assertOk()->assertCanSeeTableRecords(SchoolClass::all());
        $this->get('/admin/tokoin/campuses')->assertForbidden();
    }
}
