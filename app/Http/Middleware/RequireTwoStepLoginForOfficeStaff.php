<?php

namespace App\Http\Middleware;

use Closure;
use Filament\Auth\MultiFactor\Http\Middleware\EnsureMultiFactorAuthenticationIsEnabled;
use Filament\Facades\Filament;
use Illuminate\Http\Request;

/**
 * Two-step sign-in is offered to everyone in the staff spaces, and required
 * of office staff when STAFF_MFA_REQUIRED=true (production). Teachers may
 * turn it on from their profile.
 */
class RequireTwoStepLoginForOfficeStaff extends EnsureMultiFactorAuthenticationIsEnabled
{
    public function handle(Request $request, Closure $next): mixed
    {
        if (! Filament::auth()->user()?->mustUseTwoStepLogin()) {
            return $next($request);
        }

        return parent::handle($request, $next);
    }
}
