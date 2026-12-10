<?php

namespace Tests\Feature;

use App\Enums\AttendanceStatus;
use App\Filament\Parent\Pages\MyChildren;
use App\Filament\Teacher\Pages\MyDay;
use App\Models\AttendanceRecord;
use App\Models\TeachingAssignment;
use App\Filament\Resources\Guardians\Pages\ListGuardians;
use App\Models\Guardian;
use App\Models\Student;
use Filament\Facades\Filament;
use Livewire\Livewire;

/** Teacher, parent and student spaces: who gets in, and what they can see. */
class PortalTest extends SchoolTestCase
{
    private function as(string $email): void
    {
        $this->flushSession();
        $this->app['auth']->forgetGuards();
        $this->actingAs($this->user($email));
    }

    public function test_each_audience_lands_in_its_own_space(): void
    {
        $this->as('k.amouzou@nanya.test');
        $this->get('/enseignant/tokoin')->assertOk()->assertSee('Mes classes');
        $this->get('/enseignant/tokoin/evaluations')->assertOk();
        $this->get('/enseignant/tokoin/cahier-de-texte')->assertOk();
        $this->get('/enseignant/tokoin/emploi-du-temps')->assertOk();
        $this->get('/admin/tokoin')->assertForbidden();

        $this->as('parent@nanya.test');
        $this->get('/parent')->assertOk()->assertSee('Akossiwa')->assertSee('Sena');
        $this->get('/admin/tokoin')->assertForbidden();
        $this->get('/enseignant/tokoin')->assertForbidden();

        $this->as('eleve@nanya.test');
        $this->get('/eleve')->assertOk()->assertSee('Bonjour Akossiwa');
        $this->get('/parent')->assertForbidden();

        $this->as('etudiant@nanya.test');
        $this->get('/eleve')->assertOk()->assertSee('L3 Droit privé');

        $this->as('direction@nanya.test');
        $this->get('/parent')->assertForbidden();
        $this->get('/enseignant/tokoin')->assertForbidden();
    }

    public function test_a_teacher_only_sees_their_own_courses(): void
    {
        $this->as('k.amouzou@nanya.test');
        $this->get('/enseignant/tokoin/evaluations')->assertSee('Mathématiques')->assertDontSee('Philosophie');
        $this->get('/enseignant/bujumbura')->assertNotFound();
    }

    public function test_a_parent_cannot_open_another_family_s_child(): void
    {
        $this->as('parent@nanya.test');
        Filament::setCurrentPanel('parent');
        $stranger = Student::withoutGlobalScopes()->where('first_name', 'Yao')->firstOrFail();

        Livewire::test(MyChildren::class)
            ->set('childId', $stranger->id)
            ->assertDontSee($stranger->matricule)
            ->assertSee('Akossiwa');
    }

    public function test_the_secretariat_can_open_a_parent_account(): void
    {
        $this->as('secretariat@nanya.test');
        Filament::setCurrentPanel('admin');
        Filament::setTenant($this->establishment('tokoin'));
        $guardian = Guardian::whereNull('user_id')->firstOrFail();

        Livewire::test(ListGuardians::class)
            ->callTableAction('portalAccess', $guardian, ['email' => 'nouveau.parent@nanya.test'])
            ->assertHasNoTableActionErrors();

        $this->assertNotNull($guardian->fresh()->user_id);
        $this->as('nouveau.parent@nanya.test');
        $this->get('/parent')->assertOk()->assertSee($guardian->students()->first()->first_name);
    }

    public function test_a_teacher_takes_the_roll_call_from_their_day(): void
    {
        $this->as('k.amouzou@nanya.test');
        Filament::setCurrentPanel('teacher');
        Filament::setTenant($tokoin = $this->establishment('tokoin'));
        $this->enter('tokoin');

        $course = TeachingAssignment::whereHas('schoolClass', fn ($query) => $query->where('name', '3ème A'))
            ->whereHas('teacher.user', fn ($query) => $query->where('email', 'k.amouzou@nanya.test'))->firstOrFail();
        $students = $course->schoolClass->students();
        $absent = $students->first();

        $take = fn () => Livewire::test(MyDay::class)
            ->mountTableAction('rollCall', $course)
            ->set("mountedActions.0.data.status.{$absent->id}", AttendanceStatus::Absent->value)
            ->callMountedTableAction()
            ->assertHasNoTableActionErrors();

        $sms = app(\App\Services\Messaging\SmsGateway::class);
        $take();
        $sent = count($sms->sent);

        // Taking it again corrects the first one: no duplicates, no second message.
        $take();
        $this->assertCount($sent, $sms->sent);

        $this->assertSame($students->count(), AttendanceRecord::whereDate('date', today())->where('school_class_id', $course->school_class_id)->count());
        $this->assertSame(AttendanceStatus::Absent, AttendanceRecord::whereDate('date', today())->where('student_id', $absent->id)->first()->status);
    }
}
