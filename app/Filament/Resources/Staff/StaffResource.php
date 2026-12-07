<?php

namespace App\Filament\Resources\Staff;

use App\Filament\Resources\Staff\Pages\CreateStaff;
use App\Filament\Resources\Staff\Pages\EditStaff;
use App\Filament\Resources\Staff\Pages\ListStaff;
use App\Models\User;
use App\Support\Permissions\Access;
use BackedEnum;
use Filament\Actions\Action;
use Filament\Actions\EditAction;
use Filament\Facades\Filament;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Notifications\Notification;
use Filament\Resources\Pages\CreateRecord;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** Who works in this establishment, and with which role. */
class StaffResource extends Resource
{
    protected static ?string $model = User::class;
    protected static ?string $slug = 'personnel';
    // Accounts are global, so Filament must not put a tenant scope on the
    // User model (it would hide accounts from logins and lookups). The list
    // is scoped by hand in getEloquentQuery() instead.
    protected static bool $isScopedToTenant = false;
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedIdentification;
    protected static string|\UnitEnum|null $navigationGroup = 'Administration';
    protected static ?int $navigationSort = 0;
    protected static ?string $modelLabel = 'membre du personnel';
    protected static ?string $pluralModelLabel = 'Personnel';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'name';

    /** Role choices offered in the back-office. */
    public static function roleOptions(): array
    {
        return collect(Access::STAFF_ROLES)->mapWithKeys(fn (string $r) => [$r => Access::LABELS[$r]])->all();
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Compte')->columns(2)->columnSpanFull()->schema([
                TextInput::make('name')->label('Nom complet')->required(),
                TextInput::make('email')->label('E-mail de connexion')->email()->required()
                    ->helperText(fn ($livewire) => $livewire instanceof CreateRecord
                        ? 'Si cette personne a déjà un compte (autre établissement du groupe), elle est simplement ajoutée ici.'
                        : null)
                    ->disabled(fn ($livewire) => ! $livewire instanceof CreateRecord),
                TextInput::make('phone')->label('Téléphone')->tel(),
                TextInput::make('password')->label(fn ($livewire) => $livewire instanceof CreateRecord ? 'Mot de passe' : 'Nouveau mot de passe')
                    ->password()->revealable()->minLength(8)
                    ->required(fn ($livewire) => $livewire instanceof CreateRecord)
                    ->dehydrated(fn (?string $state) => filled($state))
                    ->helperText(fn ($livewire) => $livewire instanceof CreateRecord ? null : 'Laisser vide pour ne pas le changer.'),
            ]),
            Section::make('Rôle dans cet établissement')->columnSpanFull()->schema([
                Select::make('role')->label('Rôle')->options(static::roleOptions())->required()->dehydrated(false)
                    ->helperText('Les droits suivent le rôle ; ils ne valent que pour cet établissement.'),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with('roles'))
            ->defaultSort('name')
            ->columns([
                TextColumn::make('name')->label('Nom')->searchable()->sortable()->weight('medium'),
                TextColumn::make('email')->label('E-mail')->searchable()->fontFamily('mono'),
                TextColumn::make('phone')->label('Téléphone')->placeholder('—')->toggleable(),
                TextColumn::make('roles.name')->label('Rôle')->badge()->color('gray')
                    ->formatStateUsing(fn (string $state) => Access::LABELS[$state] ?? $state)
                    ->placeholder('Aucun rôle'),
            ])
            ->filters([
                SelectFilter::make('role')->label('Rôle')->options(static::roleOptions())
                    ->query(fn (Builder $query, array $data) => $query->when(
                        $data['value'] ?? null,
                        fn (Builder $query, string $role) => $query->role($role),
                    )),
            ])
            ->recordActions([
                EditAction::make(),
                Action::make('remove')->label('Retirer')->icon(Heroicon::OutlinedUserMinus)->color('danger')
                    ->requiresConfirmation()
                    ->modalHeading(fn (User $record) => "Retirer {$record->name} de l’établissement ?")
                    ->modalDescription('Son compte reste actif dans les autres établissements du groupe ; il perd tout accès à celui-ci.')
                    ->authorize('update')
                    ->hidden(fn (User $record) => $record->is(auth()->user()))
                    ->action(function (User $record): void {
                        $record->syncRoles([]); // roles of the current establishment only
                        $record->establishments()->detach(Filament::getTenant());
                        Notification::make()->title("{$record->name} a été retiré(e)")->success()->send();
                    }),
            ]);
    }

    public static function getEloquentQuery(): Builder
    {
        return parent::getEloquentQuery()
            ->whereHas('establishments', fn (Builder $query) => $query->whereKey(Filament::getTenant()?->getKey()));
    }

    public static function getPages(): array
    {
        return [
            'index' => ListStaff::route('/'),
            'create' => CreateStaff::route('/create'),
            'edit' => EditStaff::route('/{record}/edit'),
        ];
    }
}
