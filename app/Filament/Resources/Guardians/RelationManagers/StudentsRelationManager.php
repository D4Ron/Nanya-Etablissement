<?php

namespace App\Filament\Resources\Guardians\RelationManagers;

use App\Enums\GuardianRelationship;
use App\Filament\Resources\Students\RelationManagers\GuardiansRelationManager;
use App\Filament\Resources\Students\StudentResource;
use Filament\Actions\Action;
use Filament\Actions\AttachAction;
use Filament\Actions\DetachAction;
use Filament\Actions\EditAction;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Schemas\Schema;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

/** The children this guardian follows. */
class StudentsRelationManager extends RelationManager
{
    protected static string $relationship = 'students';
    protected static ?string $title = 'Enfants';
    protected static ?string $modelLabel = 'enfant';
    protected static ?string $pluralModelLabel = 'enfants';

    public function form(Schema $schema): Schema
    {
        return $schema->components(GuardiansRelationManager::pivotFields());
    }

    public function table(Table $table): Table
    {
        return $table
            ->recordTitle(fn ($record) => "{$record->full_name} ({$record->matricule})")
            ->columns([
                TextColumn::make('matricule')->label('Matricule')->fontFamily('mono'),
                TextColumn::make('last_name')->label('Nom')
                    ->formatStateUsing(fn ($record) => $record->full_name)->weight('medium'),
                TextColumn::make('relationship')->label('Lien')
                    ->formatStateUsing(fn ($state) => ($state instanceof GuardianRelationship ? $state : GuardianRelationship::tryFrom((string) $state))?->getLabel()),
            ])
            ->headerActions([
                AttachAction::make()->label('Lier un apprenant')
                    ->recordSelectSearchColumns(['first_name', 'last_name', 'matricule'])
                    ->schema(fn (AttachAction $action) => [
                        $action->getRecordSelect()->label('Apprenant'),
                        ...GuardiansRelationManager::pivotFields(),
                    ]),
            ])
            ->recordActions([
                Action::make('open')->label('Dossier')
                    ->url(fn ($record) => StudentResource::getUrl('view', ['record' => $record])),
                EditAction::make(),
                DetachAction::make()->label('Délier'),
            ]);
    }
}
