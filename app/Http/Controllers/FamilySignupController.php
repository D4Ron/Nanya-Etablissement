<?php

namespace App\Http\Controllers;

use App\Models\Guardian;
use App\Services\Portal\FamilySignup;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Auth;
use Illuminate\Validation\Rules\Password;

/** /acces-famille: phone number → code by SMS → password → signed in. */
class FamilySignupController extends Controller
{
    public function show(Request $request)
    {
        return view('family-signup', ['phone' => $request->session()->get('signup_phone')]);
    }

    public function sendCode(Request $request, FamilySignup $signup)
    {
        $request->validate(['phone' => 'required|string|max:32']);
        $phone = $signup->normalize($request->input('phone'));

        if (! $phone) {
            return back()->withErrors(['phone' => 'Numéro invalide.'])->withInput();
        }

        $signup->sendCode($phone);
        $request->session()->put('signup_phone', $phone);

        return redirect()->route('family-signup')->with('sent', true);
    }

    public function create(Request $request, FamilySignup $signup)
    {
        $phone = $request->session()->get('signup_phone');
        abort_unless($phone, 419);

        $data = $request->validate([
            'code' => 'required|digits:6',
            'email' => 'nullable|email|max:190',
            'password' => ['required', 'confirmed', Password::min(8)],
        ]);

        $user = $signup->complete($phone, $data['code'], $data['password'], $data['email'] ?? null);
        $request->session()->forget('signup_phone');

        Auth::login($user);
        $request->session()->regenerate();

        $isParent = Guardian::withoutGlobalScopes()->where('user_id', $user->id)->exists();

        return redirect($isParent ? '/parent' : '/eleve');
    }
}
