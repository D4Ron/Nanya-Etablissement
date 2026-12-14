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

/** Families: one simple page per child, large type, no jargon. /parent */
class ParentPanelProvider extends PanelProvider
{
    public function panel(Panel $panel): Panel
    {
        return $panel
            ->id('parent')
            ->path('parent')
            ->login(\App\Filament\Auth\Login::class)
            ->passwordReset()
            ->profile(isSimple: false)
            ->brandName('Nanya — Espace parents')
            ->brandLogo(asset('brand/nece-on-light.png'))
            ->darkMode(false)
            ->defaultAvatarProvider(\App\Support\Filament\InitialsAvatar::class)
            ->brandLogoHeight('2.25rem')
            ->favicon(asset('favicon.png'))
            ->font('Instrument Sans')
            ->colors(['primary' => Color::hex('#4f7a5a'), 'gray' => Color::Stone])
            ->topNavigation()
            ->maxContentWidth('5xl')
            ->renderHook(PanelsRenderHook::HEAD_END, fn () => view('portal.theme', ['audience' => 'parent']))
            ->discoverResources(in: app_path('Filament/Parent/Resources'), for: 'App\Filament\Parent\Resources')
            ->discoverPages(in: app_path('Filament/Parent/Pages'), for: 'App\Filament\Parent\Pages')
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
