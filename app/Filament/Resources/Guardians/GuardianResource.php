<?php

namespace App\Filament\Resources\Guardians;

use App\Filament\Resources\Guardians\Pages\CreateGuardian;
use App\Filament\Resources\Guardians\Pages\EditGuardian;
use App\Filament\Resources\Guardians\Pages\ListGuardians;
use App\Filament\Resources\Guardians\RelationManagers\StudentsRelationManager;
use App\Models\Guardian;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Forms\Components\TextInput;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Model;

class GuardianResource extends Resource
{
    protected static ?string $model = Guardian::class;
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedUsers;
    protected static string|\UnitEnum|null $navigationGroup = 'Apprenants';
    protected static ?int $navigationSort = 2;
    protected static ?string $modelLabel = 'parent ou tuteur';
    protected static ?string $pluralModelLabel = 'Parents et tuteurs';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'last_name';

    public static function getRecordTitle(?Model $record): string
    {
        return $record?->full_name ?? static::getModelLabel();
    }

    public static function getGloballySearchableAttributes(): array
    {
        return ['first_name', 'last_name', 'phone'];
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Parent ou tuteur')->columns(2)->columnSpanFull()->schema([
                TextInput::make('last_name')->label('Nom')->required(),
                TextInput::make('first_name')->label('Prénoms')->required(),
                TextInput::make('phone')->label('Téléphone')->tel()->required(),
                TextInput::make('phone_alt')->label('Autre téléphone')->tel(),
                TextInput::make('email')->label('E-mail')->email(),
                TextInput::make('profession')->label('Profession'),
                TextInput::make('address')->label('Adresse')->columnSpanFull(),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->defaultSort('last_name')
            ->columns([
                TextColumn::make('last_name')->label('Nom')->searchable()->sortable()->weight('medium'),
                TextColumn::make('first_name')->label('Prénoms')->searchable(),
                TextColumn::make('phone')->label('Téléphone')->fontFamily('mono')->searchable(),
                TextColumn::make('email')->label('E-mail')->placeholder('—')->toggleable(),
                TextColumn::make('students_count')->counts('students')->label('Enfants')->alignEnd(),
            ])
            ->recordActions([\App\Filament\Shared\PortalAccessAction::make('parent'), EditAction::make()]);
    }

    public static function getRelations(): array
    {
        return [StudentsRelationManager::class];
    }

    public static function getPages(): array
    {
        return [
            'index' => ListGuardians::route('/'),
            'create' => CreateGuardian::route('/create'),
            'edit' => EditGuardian::route('/{record}/edit'),
        ];
    }
}
