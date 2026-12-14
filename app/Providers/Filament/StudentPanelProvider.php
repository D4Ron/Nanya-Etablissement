<?php

namespace App\Providers\Filament;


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

/** Pupils and students: timetable, homework, grades. /eleve */
class StudentPanelProvider extends PanelProvider
{
    public function panel(Panel $panel): Panel
    {
        return $panel
            ->id('student')
            ->path('eleve')
            ->login(\App\Filament\Auth\Login::class)
            ->passwordReset()
            ->profile(isSimple: false)
            ->brandName('Nanya — Espace élève')
            ->brandLogo(asset('brand/nece-on-light.png'))
            ->darkMode(false)
            ->defaultAvatarProvider(\App\Support\Filament\InitialsAvatar::class)
            ->brandLogoHeight('2.25rem')
            ->favicon(asset('favicon.png'))
            ->font('Nunito')
            ->colors(['primary' => Color::hex('#c0623b'), 'gray' => Color::Zinc])
            ->topNavigation()
            ->maxContentWidth('6xl')
            ->renderHook(PanelsRenderHook::HEAD_END, fn () => view('portal.theme', ['audience' => 'student']))
            ->discoverResources(in: app_path('Filament/Student/Resources'), for: 'App\Filament\Student\Resources')
            ->discoverPages(in: app_path('Filament/Student/Pages'), for: 'App\Filament\Student\Pages')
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
