<?php

namespace App\Filament\Auth;

use App\Models\Country;
use App\Support\Phone;
use Filament\Auth\Pages\Login as BaseLogin;
use Filament\Forms\Components\TextInput;
use Filament\Schemas\Components\Component;
use Illuminate\Support\HtmlString;
use SensitiveParameter;

/**
 * Sign-in with an e-mail address or a phone number: many parents have no
 * e-mail, and created their access with their phone (/acces-famille).
 */
class Login extends BaseLogin
{
    protected function getEmailFormComponent(): Component
    {
        return TextInput::make('email')
            ->label('E-mail ou numéro de téléphone')
            ->required()
            ->autocomplete('username')
            ->autofocus()
            ->helperText(fn () => in_array(filament()->getId(), ['parent', 'student'], true)
                ? new HtmlString('Pas encore d’accès ? <a href="'.route('family-signup').'" style="text-decoration:underline">Créez-le avec votre numéro de téléphone</a>.')
                : null);
    }

    protected function getCredentialsFromFormData(#[SensitiveParameter] array $data): array
    {
        $login = trim((string) $data['email']);

        if (str_contains($login, '@')) {
            return ['email' => strtolower($login), 'password' => $data['password']];
        }

        // A phone number, typed the way people type it.
        $plain = preg_replace('/\D+/', '', $login);
        $phone = str_starts_with($login, '+') || str_starts_with($plain, '00') ? Phone::normalize($login) : null;

        if (! $phone) {
            foreach (Country::all() as $country) {
                $candidate = Phone::normalize($login, $country);
                if (\App\Models\User::where('phone', $candidate)->exists()) {
                    $phone = $candidate;
                    break;
                }
            }
        }

        return ['phone' => $phone ?? $login, 'password' => $data['password']];
    }
}
