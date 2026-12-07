<?php

namespace App\Policies;

use App\Models\User;
use Illuminate\Database\Eloquent\Model;

/**
 * Shared policy: maps Laravel/Filament abilities to "{resource}.{ability}"
 * permissions, checked against the roles the user holds in the *current*
 * establishment. Group super-admins pass through Gate::before.
 */
abstract class EstablishmentPolicy
{
    abstract protected function resource(): string;

    public function viewAny(User $user): bool { return $this->allows($user, 'view'); }
    public function view(User $user, Model $model): bool { return $this->allows($user, 'view'); }
    public function create(User $user): bool { return $this->allows($user, 'create'); }
    public function update(User $user, Model $model): bool { return $this->allows($user, 'update'); }
    public function delete(User $user, Model $model): bool { return $this->allows($user, 'delete'); }
    public function deleteAny(User $user): bool { return $this->allows($user, 'delete'); }
    public function restore(User $user, Model $model): bool { return $this->allows($user, 'delete'); }
    public function forceDelete(User $user, Model $model): bool { return false; }
    public function forceDeleteAny(User $user): bool { return false; }

    protected function allows(User $user, string $ability): bool
    {
        return $user->hasPermissionTo("{$this->resource()}.{$ability}");
    }
}
