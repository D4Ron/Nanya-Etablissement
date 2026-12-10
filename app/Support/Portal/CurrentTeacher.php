<?php

namespace App\Support\Portal;

use App\Models\StaffProfile;

/** The signed-in teacher's profile in the current establishment. */
class CurrentTeacher
{
    public static function profile(): ?StaffProfile
    {
        return once(fn () => StaffProfile::where('user_id', auth()->id())->first());
    }

    public static function id(): int
    {
        return static::profile()?->id ?? 0;
    }
}
