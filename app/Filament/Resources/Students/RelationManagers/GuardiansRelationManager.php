<?php

namespace App\Filament\Resources\Students\RelationManagers;

use App\Enums\GuardianRelationship;
use Filament\Actions\AttachAction;
use Filament\Actions\CreateAction;
use Filament\Actions\DetachAction;
use Filament\Actions\EditAction;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Forms\Components\Toggle;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Schemas\Components\Grid;
use Filament\Schemas\Schema;
use Filament\Tables\Columns\IconColumn;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

/** Parents and tutors of the student, with their role toward this child. */
class GuardiansRelationManager extends RelationManager
{
    protected static string $relationship = 'guardians';
    protected static ?string $title = 'Parents et tuteurs';
    protected static ?string $modelLabel = 'parent ou tuteur';
    protected static ?string $pluralModelLabel = 'parents et tuteurs';

    /** Fields stored on the guardian_student link. */
    public static function pivotFields(): array
    {
        return [
            Select::make('relationship')->label('Lien avec l’apprenant')
                ->options(GuardianRelationship::class)->required(),
            Grid::make(3)->schema([
                Toggle::make('is_primary_contact')->label('Contact principal'),
                Toggle::make('is_payer')->label('Paie la scolarité'),
                Toggle::make('can_pick_up')->label('Peut récupérer l’enfant')->default(true),
            ]),
        ];
    }

    public function form(Schema $schema): Schema
    {
        return $schema->columns(2)->components([
            TextInput::make('last_name')->label('Nom')->required(),
            TextInput::make('first_name')->label('Prénoms')->required(),
            TextInput::make('phone')->label('Téléphone')->tel()->required(),
            TextInput::make('phone_alt')->label('Autre téléphone')->tel(),
            TextInput::make('email')->label('E-mail')->email(),
            TextInput::make('profession')->label('Profession'),
            Grid::make(1)->columnSpanFull()->schema(static::pivotFields()),
        ]);
    }

    public function table(Table $table): Table
    {
        return $table
            ->recordTitle(fn ($record) => "{$record->full_name} ({$record->phone})")
            ->columns([
                TextColumn::make('last_name')->label('Nom')
                    ->formatStateUsing(fn ($record) => $record->full_name)->weight('medium'),
                TextColumn::make('relationship')->label('Lien')
                    ->formatStateUsing(fn ($state) => ($state instanceof GuardianRelationship ? $state : GuardianRelationship::tryFrom((string) $state))?->getLabel()),
                TextColumn::make('phone')->label('Téléphone')->fontFamily('mono'),
                IconColumn::make('is_primary_contact')->label('Contact')->boolean(),
                IconColumn::make('is_payer')->label('Payeur')->boolean(),
                IconColumn::make('can_pick_up')->label('Récupère')->boolean(),
            ])
            ->headerActions([
                CreateAction::make()->label('Nouveau parent'),
                AttachAction::make()->label('Lier un parent existant')
                    ->recordSelectSearchColumns(['first_name', 'last_name', 'phone'])
                    ->schema(fn (AttachAction $action) => [
                        $action->getRecordSelect()->label('Parent'),
                        ...static::pivotFields(),
                    ]),
            ])
            ->recordActions([
                EditAction::make(),
                DetachAction::make()->label('Délier'),
            ]);
    }
}
