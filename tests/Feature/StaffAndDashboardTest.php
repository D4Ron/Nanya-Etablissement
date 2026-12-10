<?php

namespace Tests\Feature;

use App\Filament\Resources\Staff\Pages\CreateStaff;
use App\Filament\Resources\Staff\Pages\EditStaff;
use App\Filament\Resources\Staff\Pages\ListStaff;
use App\Filament\Widgets\ClassFill;
use App\Filament\Widgets\HeadcountByCycle;
use App\Filament\Widgets\SchoolOverview;
use App\Models\User;
use App\Support\Permissions\Access;
use App\Support\Tenancy\TenantContext;
use Filament\Facades\Filament;
use Livewire\Livewire;

class StaffAndDashboardTest extends SchoolTestCase
{
    private function signIn(string $email, string $slug): void
    {
        $this->flushSession();
        $this->app['auth']->forgetGuards();
        $this->actingAs($this->user($email));
        Filament::setCurrentPanel('admin');
        Filament::setTenant($this->establishment($slug));
    }

    public function test_the_director_sees_only_this_establishments_staff(): void
    {
        $this->signIn('direction@nanya.test', 'tokoin');

        Livewire::test(ListStaff::class)
            ->set('tableRecordsPerPage', 'all')
            ->assertCanSeeTableRecords([$this->user('secretariat@nanya.test'), $this->user('comptabilite@nanya.test')])
            ->assertCanNotSeeTableRecords([$this->user('direction.bujumbura@nanya.test'), $this->user('admin@nanya.test')]);
    }

    public function test_adding_a_new_member_creates_the_account_with_a_role_here_only(): void
    {
        $this->signIn('direction@nanya.test', 'tokoin');

        Livewire::test(CreateStaff::class)
            ->fillForm(['name' => 'Kafui Agbo', 'email' => 'k.agbo@nanya.test', 'password' => 'motdepasse1', 'role' => Access::TEACHER])
            ->call('create')
            ->assertHasNoFormErrors();

        $user = $this->user('k.agbo@nanya.test');
        $this->assertTrue($user->establishments()->where('slug', 'tokoin')->exists());
        $this->assertTrue($user->hasRole(Access::TEACHER));

        app(TenantContext::class)->set($this->establishment('bujumbura'));
        $user->unsetRelation('roles');
        $this->assertFalse($user->hasRole(Access::TEACHER));
    }

    public function test_an_existing_account_is_reused_not_duplicated(): void
    {
        $this->signIn('direction.bujumbura@nanya.test', 'bujumbura');

        Livewire::test(CreateStaff::class)
            ->fillForm(['name' => 'Autre nom', 'email' => 'comptabilite@nanya.test', 'password' => 'ignore-moi-1', 'role' => Access::ACCOUNTANT])
            ->call('create')
            ->assertHasNoFormErrors();

        $this->assertSame(1, User::where('email', 'comptabilite@nanya.test')->count());
        $accountant = $this->user('comptabilite@nanya.test');
        $this->assertSame(2, $accountant->establishments()->count());
        $this->assertNotSame('Autre nom', $accountant->name);
    }

    public function test_changing_a_role_and_removing_a_member(): void
    {
        $this->signIn('direction@nanya.test', 'tokoin');
        $secretary = $this->user('secretariat@nanya.test');

        Livewire::test(EditStaff::class, ['record' => $secretary->getRouteKey()])
            ->assertSchemaStateSet(['role' => Access::SECRETARY])
            ->fillForm(['role' => Access::ACCOUNTANT])
            ->call('save')
            ->assertHasNoFormErrors();

        $secretary->unsetRelation('roles');
        $this->assertSame([Access::ACCOUNTANT], $secretary->getRoleNames()->all());

        Livewire::test(ListStaff::class)->callTableAction('remove', $secretary);

        $this->assertFalse($secretary->establishments()->where('slug', 'tokoin')->exists());
        $this->assertSame([], $secretary->fresh()->getRoleNames()->all());
    }

    public function test_only_the_director_manages_staff(): void
    {
        $this->signIn('secretariat@nanya.test', 'tokoin');
        $this->get('/admin/tokoin/personnel')->assertForbidden();

        $this->signIn('direction@nanya.test', 'tokoin');
        $this->get('/admin/tokoin/personnel')->assertOk();
        $this->get('/admin/tokoin/personnel/create')->assertOk();
    }

    public function test_dashboard_widgets_render_with_this_establishments_figures(): void
    {
        $this->signIn('secretariat@nanya.test', 'tokoin');

        Livewire::test(SchoolOverview::class)->assertOk()->assertSee('Inscrits 2026 – 2027')->assertSee('8');
        Livewire::test(HeadcountByCycle::class)->assertOk();
        Livewire::test(ClassFill::class)->assertOk();

        $this->get('/admin/tokoin')->assertOk();
    }

    public function test_validation_messages_are_in_french(): void
    {
        $this->signIn('direction@nanya.test', 'tokoin');

        Livewire::test(CreateStaff::class)
            ->fillForm(['name' => '', 'email' => 'pas-un-email', 'password' => 'x', 'role' => Access::TEACHER])
            ->call('create')
            ->assertHasFormErrors(['name' => 'required', 'email' => 'email'])
            ->assertSee('est obligatoire');
    }
}
