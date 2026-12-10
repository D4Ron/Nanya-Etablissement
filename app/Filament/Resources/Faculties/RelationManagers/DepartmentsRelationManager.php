<?php

namespace App\Filament\Resources\Faculties\RelationManagers;

use Filament\Actions\CreateAction;
use Filament\Actions\EditAction;
use Filament\Forms\Components\TextInput;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Schemas\Schema;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

class DepartmentsRelationManager extends RelationManager
{
    protected static string $relationship = 'departments';

    protected static ?string $title = 'Départements';

    protected static ?string $modelLabel = 'département';

    public function form(Schema $schema): Schema
    {
        return $schema->components([TextInput::make('name')->label('Nom')->required()]);
    }

    public function table(Table $table): Table
    {
        return $table
            ->columns([
                TextColumn::make('name')->label('Département')->weight('medium'),
                TextColumn::make('programmes.name')->label('Filières')->badge()->color('gray'),
            ])
            ->headerActions([CreateAction::make()])
            ->recordActions([EditAction::make()]);
    }
}
