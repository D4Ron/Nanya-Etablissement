<?php

namespace App\Providers\Filament;

use App\Models\Establishment;
use Filament\Http\Middleware\Authenticate;
use Filament\Http\Middleware\AuthenticateSession;
use Filament\Http\Middleware\DisableBladeIconComponents;
use Filament\Http\Middleware\DispatchServingFilamentEvent;
use Filament\Navigation\NavigationGroup;
use Filament\Pages\Dashboard;
use Filament\Panel;
use Filament\PanelProvider;
use Filament\Support\Colors\Color;
use Illuminate\Cookie\Middleware\AddQueuedCookiesToResponse;
use Illuminate\Cookie\Middleware\EncryptCookies;
use Illuminate\Foundation\Http\Middleware\VerifyCsrfToken;
use Illuminate\Routing\Middleware\SubstituteBindings;
use Illuminate\Session\Middleware\StartSession;
use Illuminate\View\Middleware\ShareErrorsFromSession;

/**
 * Staff back-office: direction, secretariat, accounting, and (read-only for
 * now) teachers. Every page runs inside one establishment, chosen from the
 * tenant menu; /admin/{slug}/...
 */
class AdminPanelProvider extends PanelProvider
{
    public function panel(Panel $panel): Panel
    {
        return $panel
            ->default()
            ->id('admin')
            ->path('admin')
            ->login(\App\Filament\Auth\Login::class)
            ->passwordReset()
            ->profile(isSimple: false)
            ->multiFactorAuthentication([\Filament\Auth\MultiFactor\App\AppAuthentication::make()->recoverable()->brandName('Nanya')], isRequired: true)
            ->multiFactorAuthenticationRequiredMiddlewareName(\App\Http\Middleware\RequireTwoStepLoginForOfficeStaff::class)
            ->brandName('Nanya Établissement')
            ->brandLogo(asset('brand/nece-on-light.png'))
            ->darkMode(false)
            ->defaultAvatarProvider(\App\Support\Filament\InitialsAvatar::class)
            ->brandLogoHeight('2.25rem')
            ->favicon(asset('favicon.png'))
            ->font('Instrument Sans')
            ->colors([
                'primary' => Color::hex('#b8883e'),
                'gray' => Color::Stone,
            ])
            ->tenant(Establishment::class, slugAttribute: 'slug')
            ->tenantProfile(\App\Filament\Pages\Tenancy\EstablishmentSettings::class)
            ->searchableTenantMenu()
            ->navigationGroups([
                NavigationGroup::make('Apprenants'),
                NavigationGroup::make('Vie scolaire'),
                NavigationGroup::make('Pédagogie'),
                NavigationGroup::make('Finances'),
                NavigationGroup::make('Administration'),
            ])
            ->sidebarCollapsibleOnDesktop()
            ->readOnlyRelationManagersOnResourceViewPagesByDefault(false)
            ->discoverResources(in: app_path('Filament/Resources'), for: 'App\Filament\Resources')
            ->discoverPages(in: app_path('Filament/Pages'), for: 'App\Filament\Pages')
            ->pages([
                Dashboard::class,
            ])
            ->discoverWidgets(in: app_path('Filament/Widgets'), for: 'App\Filament\Widgets')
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
            ->authMiddleware([
                Authenticate::class,
            ]);
    }
}
