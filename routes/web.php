<?php

use App\Http\Controllers\OnlinePaymentController;
use Illuminate\Support\Facades\Route;

Route::get('/', function () {
    return view('home');
});

Route::view('/confidentialite', 'privacy')->name('privacy');

// Online payment: the family's return from the provider's page, and the provider's webhook.
Route::get('/paiement-en-ligne/{onlinePayment}/retour', [OnlinePaymentController::class, 'back'])
    ->middleware('auth')->name('online-payment.return');
Route::post('/paiement-en-ligne/webhook/fedapay', [OnlinePaymentController::class, 'webhook'])
    ->middleware('throttle:60,1')->name('online-payment.webhook');

// Families create their own access with a code received by SMS.
Route::get('/acces-famille', [\App\Http\Controllers\FamilySignupController::class, 'show'])->name('family-signup');
Route::post('/acces-famille/code', [\App\Http\Controllers\FamilySignupController::class, 'sendCode'])->middleware('throttle:5,10')->name('family-signup.code');
Route::post('/acces-famille/compte', [\App\Http\Controllers\FamilySignupController::class, 'create'])->middleware('throttle:10,10')->name('family-signup.create');
