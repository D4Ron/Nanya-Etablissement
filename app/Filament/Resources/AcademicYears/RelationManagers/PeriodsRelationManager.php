<?php

namespace App\Filament\Resources\AcademicYears\RelationManagers;

use App\Enums\PeriodType;
use Filament\Actions\CreateAction;
use Filament\Actions\DeleteAction;
use Filament\Actions\EditAction;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Schemas\Schema;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

/** Trimesters or semesters of the year. */
class PeriodsRelationManager extends RelationManager
{
    protected static string $relationship = 'periods';
    protected static ?string $title = 'Trimestres et semestres';
    protected static ?string $modelLabel = 'période';
    protected static ?string $pluralModelLabel = 'périodes';

    public function form(Schema $schema): Schema
    {
        return $schema->columns(2)->components([
            Select::make('type')->label('Type')->options(PeriodType::class)->default(PeriodType::Trimester)->required(),
            TextInput::make('position')->label('Ordre')->numeric()->minValue(1)->maxValue(3)->required(),
            TextInput::make('name')->label('Libellé')->placeholder('Trimestre 1')->required()->columnSpanFull(),
            DatePicker::make('starts_on')->label('Début')->required(),
            DatePicker::make('ends_on')->label('Fin')->required()->after('starts_on'),
        ]);
    }

    public function table(Table $table): Table
    {
        return $table
            ->defaultSort('position')
            ->columns([
                TextColumn::make('name')->label('Période')->weight('medium'),
                TextColumn::make('type')->label('Type'),
                TextColumn::make('starts_on')->label('Début')->date('d/m/Y'),
                TextColumn::make('ends_on')->label('Fin')->date('d/m/Y'),
            ])
            ->headerActions([CreateAction::make()])
            ->recordActions([EditAction::make(), DeleteAction::make()]);
    }
}
