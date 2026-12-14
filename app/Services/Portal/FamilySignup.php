<?php

namespace App\Services\Portal;

use App\Models\Country;
use App\Models\Guardian;
use App\Models\Student;
use App\Models\User;
use App\Notifications\SignupCode;
use App\Support\Phone;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Notification;
use Illuminate\Validation\ValidationException;

/**
 * A parent (or an adult student) creates their own access: the phone number
 * the school already has on file receives a code; the code proves the phone
 * is theirs, then every record with that number is linked to one account.
 * Nobody types a password the school gave them.
 */
class FamilySignup
{
    public const TTL_MINUTES = 10;
    public const MAX_ATTEMPTS = 5;
    public const MAX_CODES_PER_HOUR = 3;

    /** Guardians and university students on file with this number, in any establishment. */
    public function records(string $phone): Collection
    {
        $variants = collect(Country::all())->flatMap(fn ($c) => Phone::variants($phone, $c))->unique()->values()->all();

        $guardians = Guardian::withoutGlobalScopes()->whereIn('phone', $variants)->get();
        $students = Student::withoutGlobalScopes()->whereNull('deleted_at')->whereIn('phone', $variants)->get()
            ->filter(fn (Student $s) => $s->isUniversityStudent());

        return $guardians->concat($students)->values();
    }

    /** Normalises what the person typed: with "+228…", "00228…", or a local number of one of our countries. */
    public function normalize(string $typed): ?string
    {
        $typed = trim($typed);
        if (str_starts_with($typed, '+') || str_starts_with(preg_replace('/\s+/', '', $typed), '00')) {
            $n = Phone::normalize($typed);

            return Phone::isPlausible($n) ? $n : null;
        }

        // A local number: the country where it is on file.
        foreach (Country::all() as $country) {
            $n = Phone::normalize($typed, $country);
            if (Phone::isPlausible($n) && $this->records($n)->isNotEmpty()) {
                return $n;
            }
        }

        $n = Phone::normalize($typed, Country::first());

        return Phone::isPlausible($n) ? $n : null;
    }

    /** Sends a code when the number is on file. Says nothing either way, so numbers cannot be probed. */
    public function sendCode(string $phone): void
    {
        if ($this->records($phone)->isEmpty()) {
            return;
        }

        $recent = DB::table('signup_codes')->where('phone', $phone)->where('created_at', '>', now()->subHour())->count();
        if ($recent >= self::MAX_CODES_PER_HOUR) {
            return;
        }

        $code = (string) random_int(100000, 999999);
        DB::table('signup_codes')->insert([
            'phone' => $phone, 'code_hash' => Hash::make($code),
            'expires_at' => now()->addMinutes(self::TTL_MINUTES), 'created_at' => now(), 'updated_at' => now(),
        ]);

        Notification::route('sms', $phone)->notify(new SignupCode($code));
    }

    /** Checks the code and creates (or completes) the account. */
    public function complete(string $phone, string $code, string $password, ?string $email): User
    {
        $row = DB::table('signup_codes')->where('phone', $phone)->whereNull('used_at')
            ->where('expires_at', '>', now())->latest('id')->first();

        if (! $row || $row->attempts >= self::MAX_ATTEMPTS) {
            throw ValidationException::withMessages(['code' => 'Code expiré : demandez-en un nouveau.']);
        }

        if (! Hash::check($code, $row->code_hash)) {
            DB::table('signup_codes')->where('id', $row->id)->increment('attempts');
            throw ValidationException::withMessages(['code' => 'Code incorrect.']);
        }

        $records = $this->records($phone);
        if ($records->isEmpty()) {
            throw ValidationException::withMessages(['code' => 'Ce numéro n’est plus enregistré à l’école.']);
        }

        $email = $email ? strtolower(trim($email)) : null;

        return DB::transaction(function () use ($row, $phone, $password, $email, $records) {
            DB::table('signup_codes')->where('id', $row->id)->update(['used_at' => now()]);

            // The account already linked to one of these records, or one with this phone.
            $user = User::whereIn('id', $records->pluck('user_id')->filter())->first()
                ?? User::where('phone', $phone)->first();

            if ($email && User::where('email', $email)->when($user, fn ($q) => $q->whereKeyNot($user->id))->exists()) {
                throw ValidationException::withMessages(['email' => 'Cet e-mail est déjà utilisé par un autre compte.']);
            }

            // Staff accounts are reset by the school, never from this public page.
            if ($user && ($user->is_super_admin || $user->hasOfficeRole() || $user->staffProfiles()->exists())) {
                throw ValidationException::withMessages(['code' => 'Ce numéro appartient à un compte du personnel : demandez à la direction de réinitialiser l’accès.']);
            }

            $name = $records->first()->full_name;

            if ($user) {
                $user->forceFill(array_filter(['password' => $password, 'phone' => $phone, 'email' => $email ?: $user->email]))->save();
            } else {
                $user = User::create(['name' => $name, 'phone' => $phone, 'email' => $email, 'password' => $password]);
            }

            foreach ($records as $record) {
                if ($record->user_id === null || $record->user_id === $user->id) {
                    $record->forceFill(['user_id' => $user->id])->saveQuietly();
                }
            }

            return $user;
        });
    }
}
