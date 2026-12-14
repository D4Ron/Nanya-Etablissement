<?php

namespace App\Providers;

use App\Models;
use App\Models\User;
use App\Observers\AttendanceObserver;
use App\Observers\AuditObserver;
use App\Services\Messaging\LogSmsGateway;
use App\Services\Messaging\SmsGateway;
use App\Support\Tenancy\TenantContext;
use Filament\Events\TenantSet;
use Filament\Forms\Components\DatePicker;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Support\Facades\Event;
use Illuminate\Support\Facades\Gate;
use Illuminate\Support\ServiceProvider;

class AppServiceProvider extends ServiceProvider
{
    /** Models whose every change is written to the audit log. */
    private const AUDITED = [
        Models\Student::class, Models\Guardian::class, Models\Enrolment::class, Models\AdmissionApplication::class,
        Models\Grade::class, Models\Assessment::class, Models\AttendanceRecord::class, Models\YearDecision::class,
        Models\Invoice::class, Models\Payment::class, Models\FeeItem::class, Models\TimetableSlot::class,
        Models\TeachingAssignment::class, Models\StaffProfile::class, Models\BankSlip::class,
        Models\BankStatementLine::class, Models\LectureCheck::class,
    ];

    public function register(): void
    {
        $this->app->scoped(TenantContext::class);

        // The provider is chosen in .env (SMS_DRIVER); see config/services.php.
        $this->app->bind(\App\Services\Billing\MobileMoney\MobileMoneyProvider::class, fn () => new \App\Services\Billing\MobileMoney\FedaPayProvider(config('services.fedapay')));

        $this->app->singleton(SmsGateway::class, function () {
            $config = config('services.sms');

            return match ($config['driver']) {
                'http' => new \App\Services\Messaging\HttpSmsGateway($config['http'] + ['sender' => $config['sender']]),
                'twilio' => new \App\Services\Messaging\TwilioSmsGateway($config['twilio']),
                default => new LogSmsGateway,
            };
        });
    }

    public function boot(): void
    {
        // French dates everywhere, whatever the browser locale.
        DatePicker::configureUsing(fn (DatePicker $picker) => $picker->native(false)->displayFormat('d/m/Y')->firstDayOfWeek(1));

        if (! $this->app->isProduction()) {
            Model::preventAccessingMissingAttributes();
            Model::preventSilentlyDiscardingAttributes();
        }

        // Group super-admins can do everything, in every establishment.
        Gate::before(fn (User $user) => $user->is_super_admin ? true : null);

        // The back-office picks an establishment: make it the context for
        // data isolation and for per-establishment roles.
        Event::listen(TenantSet::class, function (TenantSet $event): void {
            app(TenantContext::class)->set($event->getTenant());
            $event->getUser()->unsetRelation('roles')->unsetRelation('permissions');
        });

        foreach (self::AUDITED as $model) {
            $model::observe(AuditObserver::class);
        }

        Models\AttendanceRecord::observe(AttendanceObserver::class);
    }
}
