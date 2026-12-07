<?php

namespace App\Policies;

use App\Models\User;
use Illuminate\Database\Eloquent\Model;

/**
 * Staff accounts of the current establishment.
 *
 * An account is global (one login for every school a person works in), so a
 * director manages membership and the role here, never the account's
 * existence: accounts are not deleted from the back-office, and group
 * super-admins can only be changed by another super-admin.
 */
class UserPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'users';
    }

    public function update(User $user, Model $model): bool
    {
        if ($model->is_super_admin) {
            return false; // super-admins pass through Gate::before
        }

        return parent::update($user, $model);
    }

    public function delete(User $user, Model $model): bool { return false; }
    public function deleteAny(User $user): bool { return false; }
    public function restore(User $user, Model $model): bool { return false; }
}
