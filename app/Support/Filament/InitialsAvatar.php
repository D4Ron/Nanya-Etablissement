<?php

namespace App\Support\Filament;

use Filament\AvatarProviders\Contracts\AvatarProvider;
use Filament\Facades\Filament;
use Illuminate\Database\Eloquent\Model;

/** Light initials drawn here, so no name is sent to an outside avatar service. */
class InitialsAvatar implements AvatarProvider
{
    public function get(Model $record): string
    {
        $initials = collect(preg_split('/\s+/', trim(Filament::getNameForDefaultAvatar($record))))
            ->map(fn (string $word) => mb_substr($word, 0, 1))->filter(fn ($c) => preg_match('/\pL/u', $c))->take(2)->implode('');

        return 'data:image/svg+xml;base64,'.base64_encode('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" fill="#e6ebf3"/><text x="32" y="41" text-anchor="middle" font-family="sans-serif" font-size="25" fill="#26386b">'.e(mb_strtoupper($initials)).'</text></svg>');
    }
}
