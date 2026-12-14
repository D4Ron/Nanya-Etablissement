<?php

namespace App\Http\Controllers;

use App\Models\OnlinePayment;
use App\Services\Billing\MobileMoney\MobileMoneyProvider;
use App\Services\Billing\OnlinePayments;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;

/** The family's return from the provider's page, and the provider's webhook. */
class OnlinePaymentController extends Controller
{
    public function back(OnlinePayment $onlinePayment, OnlinePayments $payments)
    {
        $online = OnlinePayment::withoutGlobalScopes()->findOrFail($onlinePayment->getKey());
        abort_unless($online->user_id === auth()->id(), 403);

        try {
            $online = $payments->settle($online);
        } catch (\Throwable $e) {
            Log::error('Paiement en ligne : statut introuvable', ['id' => $online->id, 'error' => $e->getMessage()]);
        }

        return view('online-payment-result', ['online' => $online->fresh(['invoice.student', 'invoice.establishment.country', 'payment'])]);
    }

    public function webhook(Request $request, MobileMoneyProvider $provider, OnlinePayments $payments)
    {
        $reference = $provider->webhookReference($request->getContent(), $request->headers->all());

        if (! $reference) {
            return response()->json(['ok' => false], 400);
        }

        $online = OnlinePayment::withoutGlobalScopes()->where('provider', $provider->name())->where('provider_reference', $reference)->first();

        if ($online) {
            $payments->settle($online);
        }

        return response()->json(['ok' => true]);
    }
}
