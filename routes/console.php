<?php

use App\Models\OnlinePayment;
use App\Services\Billing\OnlinePayments;
use Illuminate\Support\Facades\Artisan;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schedule;

// Online payments whose webhook never arrived: ask the provider directly.
Artisan::command('payments:check-pending', function (OnlinePayments $payments) {
    $pending = OnlinePayment::withoutGlobalScopes()->where('status', 'pending')->whereNotNull('provider_reference')
        ->where('created_at', '<', now()->subMinutes(10))->where('created_at', '>', now()->subDays(3))->get();

    foreach ($pending as $online) {
        try {
            $this->line("#{$online->id}: ".$payments->settle($online)->status);
        } catch (Throwable $e) {
            report($e);
        }
    }
})->purpose('Re-check online payments that are still pending');

Schedule::command('payments:check-pending')->everyFifteenMinutes()->withoutOverlapping();

// One-time sign-up codes are useless once they have expired.
Schedule::call(fn () => DB::table('signup_codes')->where('created_at', '<', now()->subDay())->delete())->daily();

Schedule::command('queue:prune-failed --hours=720')->daily();
