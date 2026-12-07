<?php

namespace Database\Seeders;

use App\Support\Permissions\Access;
use Illuminate\Database\Seeder;
use Spatie\Permission\Models\Permission;
use Spatie\Permission\Models\Role;
use Spatie\Permission\PermissionRegistrar;

/** Idempotent: re-run it after changing App\Support\Permissions\Access. */
class RolesAndPermissionsSeeder extends Seeder
{
    public function run(): void
    {
        $registrar = app(PermissionRegistrar::class);
        $registrar->forgetCachedPermissions();
        $previousTeam = getPermissionsTeamId();
        setPermissionsTeamId(null); // global role definitions, granted per establishment

        foreach (Access::allPermissions() as $name) {
            Permission::findOrCreate($name, 'web');
        }

        foreach (Access::matrix() as $role => $permissions) {
            Role::findOrCreate($role, 'web')->syncPermissions($permissions);
        }

        setPermissionsTeamId($previousTeam);
        $registrar->forgetCachedPermissions();
    }
}
