<?php

namespace Tests\Feature;

use App\Models\Establishment;
use App\Models\User;
use App\Support\Tenancy\TenantContext;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

/**
 * Runs against the demo seed: "tokoin" (school, prefix NY, 8 students)
 * and "bujumbura" (university, prefix NB, 2 students).
 */
abstract class SchoolTestCase extends TestCase
{
    use RefreshDatabase;

    protected bool $seed = true;

    protected function establishment(string $slug): Establishment
    {
        return Establishment::where('slug', $slug)->firstOrFail();
    }

    protected function user(string $email): User
    {
        return User::where('email', $email)->firstOrFail();
    }

    protected function enter(string $slug): Establishment
    {
        $establishment = $this->establishment($slug);
        app(TenantContext::class)->set($establishment);

        return $establishment;
    }
}
