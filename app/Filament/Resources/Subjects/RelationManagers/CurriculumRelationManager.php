<?php

namespace App\Filament\Resources\Subjects\RelationManagers;

use App\Models\Level;
use Filament\Actions\CreateAction;
use Filament\Actions\DeleteAction;
use Filament\Actions\EditAction;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Schemas\Schema;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

/** Where the subject is taught, with its coefficient (or credits at university). */
class CurriculumRelationManager extends RelationManager
{
    protected static string $relationship = 'curriculum';
    protected static ?string $title = 'Programme par niveau';
    protected static ?string $modelLabel = 'niveau';

    public function form(Schema $schema): Schema
    {
        return $schema->columns(2)->components([
            Select::make('level_id')->label('Niveau')->required()->searchable()
                ->options(fn () => Level::with('cycle')->orderBy('position')->get()
                    ->groupBy(fn (Level $l) => $l->cycle->name)->map(fn ($g) => $g->pluck('name', 'id'))->toArray()),
            TextInput::make('coefficient')->label('Coefficient')->numeric()->minValue(0.5)->maxValue(10)->step(0.5)->default(1)->required(),
            TextInput::make('credits')->label('Crédits (LMD)')->numeric()->minValue(1)->maxValue(30),
            TextInput::make('weekly_hours')->label('Heures par semaine')->numeric()->minValue(0.5)->maxValue(20)->step(0.5),
        ]);
    }

    public function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn ($query) => $query->with('level.cycle'))
            ->columns([
                TextColumn::make('level.cycle.name')->label('Cycle'),
                TextColumn::make('level.name')->label('Niveau')->weight('medium'),
                TextColumn::make('coefficient')->label('Coef.')->alignEnd(),
                TextColumn::make('credits')->label('Crédits')->placeholder('—')->alignEnd(),
                TextColumn::make('weekly_hours')->label('h / sem.')->placeholder('—')->alignEnd(),
            ])
            ->headerActions([CreateAction::make()->label('Ajouter un niveau')])
            ->recordActions([EditAction::make(), DeleteAction::make()]);
    }
}
