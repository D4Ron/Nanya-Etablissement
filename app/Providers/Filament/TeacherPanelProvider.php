<?php

namespace App\Providers\Filament;

use App\Models\Establishment;
use Filament\Http\Middleware\Authenticate;
use Filament\Http\Middleware\AuthenticateSession;
use Filament\Http\Middleware\DisableBladeIconComponents;
use Filament\Http\Middleware\DispatchServingFilamentEvent;
use Filament\Panel;
use Filament\PanelProvider;
use Filament\Support\Colors\Color;
use Filament\View\PanelsRenderHook;
use Illuminate\Cookie\Middleware\AddQueuedCookiesToResponse;
use Illuminate\Cookie\Middleware\EncryptCookies;
use Illuminate\Foundation\Http\Middleware\VerifyCsrfToken;
use Illuminate\Routing\Middleware\SubstituteBindings;
use Illuminate\Session\Middleware\StartSession;
use Illuminate\View\Middleware\ShareErrorsFromSession;

/** Teachers: their day, roll call, grades and lesson log. /enseignant/{establishment}/... */
class TeacherPanelProvider extends PanelProvider
{
    public function panel(Panel $panel): Panel
    {
        return $panel
            ->id('teacher')
            ->path('enseignant')
            ->login(\App\Filament\Auth\Login::class)
            ->passwordReset()
            ->profile(isSimple: false)
            ->multiFactorAuthentication([\Filament\Auth\MultiFactor\App\AppAuthentication::make()->recoverable()->brandName('Nanya')], isRequired: true)
            ->multiFactorAuthenticationRequiredMiddlewareName(\App\Http\Middleware\RequireTwoStepLoginForOfficeStaff::class)
            ->brandName('Nanya — Espace enseignant')
            ->brandLogo(asset('brand/nece-on-light.png'))
            ->darkMode(false)
            ->defaultAvatarProvider(\App\Support\Filament\InitialsAvatar::class)
            ->brandLogoHeight('2.25rem')
            ->favicon(asset('favicon.png'))
            ->font('Instrument Sans')
            ->colors(['primary' => Color::hex('#3d5a80'), 'gray' => Color::Slate])
            ->tenant(Establishment::class, slugAttribute: 'slug')
            ->sidebarCollapsibleOnDesktop()
            ->renderHook(PanelsRenderHook::HEAD_END, fn () => view('portal.theme', ['audience' => 'teacher']))
            ->discoverResources(in: app_path('Filament/Teacher/Resources'), for: 'App\Filament\Teacher\Resources')
            ->discoverPages(in: app_path('Filament/Teacher/Pages'), for: 'App\Filament\Teacher\Pages')
            ->middleware([
                EncryptCookies::class,
                AddQueuedCookiesToResponse::class,
                StartSession::class,
                AuthenticateSession::class,
                ShareErrorsFromSession::class,
                VerifyCsrfToken::class,
                SubstituteBindings::class,
                DisableBladeIconComponents::class,
                DispatchServingFilamentEvent::class,
            ])
            ->authMiddleware([Authenticate::class]);
    }
}
