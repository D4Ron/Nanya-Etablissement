<?php

namespace App\Filament\Shared;

use App\Models\User;
use Filament\Actions\Action;
use Filament\Forms\Components\TextInput;
use Filament\Notifications\Notification;
use Filament\Support\Icons\Heroicon;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Support\Str;

/**
 * Gives a guardian (parent space) or a pupil (pupil space) a sign-in.
 * Re-uses an existing account with the same e-mail, so a parent with
 * children in two establishments has a single login.
 */
class PortalAccessAction
{
    public static function make(string $space): Action
    {
        return Action::make('portalAccess')
            ->label(fn (Model $record) => $record->user_id ? 'Accès '.$space.' actif' : 'Créer l’accès '.$space)
            ->icon(Heroicon::OutlinedKey)
            ->color('gray')
            ->disabled(fn (Model $record) => $record->user_id !== null)
            ->authorize('update')
            ->modalDescription('Un mot de passe provisoire est généré ; communiquez-le à la personne, qui pourra le changer.')
            ->fillForm(fn (Model $record) => ['email' => $record->email ?? null])
            ->schema([TextInput::make('email')->label('E-mail de connexion')->email()->required()])
            ->action(function (Model $record, array $data): void {
                $password = Str::password(10, symbols: false);
                $user = User::firstOrCreate(['email' => strtolower($data['email'])], ['name' => $record->full_name, 'password' => $password]);
                $record->forceFill(['user_id' => $user->id])->save();

                Notification::make()->title('Accès créé')->persistent()->success()
                    ->body($user->wasRecentlyCreated ? "Identifiant : {$user->email} — mot de passe provisoire : {$password}" : "Compte existant relié : {$user->email}")
                    ->send();
            });
    }
}
