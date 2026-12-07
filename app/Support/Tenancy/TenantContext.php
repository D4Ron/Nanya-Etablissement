<?php

namespace App\Support\Tenancy;

use App\Models\Establishment;
use Spatie\Permission\PermissionRegistrar;

/**
 * Holds the establishment the current request (or job, or command) works for.
 *
 * Every model using BelongsToEstablishment is filtered to this establishment
 * and new rows are stamped with it. Set it once at the edge of the app:
 * Filament does it through the TenantSet event, the future API through its
 * middleware, and jobs/commands with run().
 */
class TenantContext
{
    private ?Establishment $establishment = null;

    public function set(?Establishment $establishment): void
    {
        $this->establishment = $establishment;

        // Roles and permissions are scoped per establishment (spatie "teams").
        app(PermissionRegistrar::class)->setPermissionsTeamId($establishment?->getKey());
    }

    public function get(): ?Establishment
    {
        return $this->establishment;
    }

    public function id(): ?int
    {
        return $this->establishment?->getKey();
    }

    public function has(): bool
    {
        return $this->establishment !== null;
    }

    public function clear(): void
    {
        $this->set(null);
    }

    /**
     * Run a callback inside an establishment, then restore the previous one.
     *
     * @template T
     *
     * @param  callable(): T  $callback
     * @return T
     */
    public function run(Establishment $establishment, callable $callback): mixed
    {
        $previous = $this->establishment;
        $this->set($establishment);

        try {
            return $callback();
        } finally {
            $this->set($previous);
        }
    }
}
