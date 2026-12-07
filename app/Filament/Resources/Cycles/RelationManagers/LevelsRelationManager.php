<?php

namespace App\Filament\Resources\Cycles\RelationManagers;

use Filament\Actions\CreateAction;
use Filament\Actions\DeleteAction;
use Filament\Actions\EditAction;
use Filament\Forms\Components\TextInput;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Schemas\Schema;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

class LevelsRelationManager extends RelationManager
{
    protected static string $relationship = 'levels';
    protected static ?string $title = 'Niveaux';
    protected static ?string $modelLabel = 'niveau';
    protected static ?string $pluralModelLabel = 'niveaux';

    public function form(Schema $schema): Schema
    {
        return $schema->columns(2)->components([
            TextInput::make('name')->label('Niveau')->placeholder('CM2, 3ème, L2…')->required(),
            TextInput::make('code')->label('Code')->maxLength(16),
        ]);
    }

    public function table(Table $table): Table
    {
        return $table
            ->defaultSort('position')
            ->reorderable('position')
            ->columns([
                TextColumn::make('name')->label('Niveau')->weight('medium'),
                TextColumn::make('code')->label('Code')->fontFamily('mono'),
                TextColumn::make('school_classes_count')->counts('schoolClasses')->label('Classes')->alignEnd(),
            ])
            ->headerActions([CreateAction::make()])
            ->recordActions([EditAction::make(), DeleteAction::make()]);
    }
}
