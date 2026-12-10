<?php

namespace App\Policies;

use App\Models\User;
use Illuminate\Database\Eloquent\Model;

/** The audit log is read-only for everyone, super-admins included in the UI. */
class AuditLogPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'audit_logs';
    }

    public function create(User $user): bool { return false; }
    public function update(User $user, Model $model): bool { return false; }
    public function delete(User $user, Model $model): bool { return false; }
    public function deleteAny(User $user): bool { return false; }
}
