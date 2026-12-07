<?php

namespace App\Filament\Resources\Cycles;

use App\Enums\CycleType;
use App\Enums\PeriodType;
use App\Filament\Resources\Cycles\Pages\CreateCycle;
use App\Filament\Resources\Cycles\Pages\EditCycle;
use App\Filament\Resources\Cycles\Pages\ListCycles;
use App\Filament\Resources\Cycles\RelationManagers\LevelsRelationManager;
use App\Models\Cycle;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Components\Utilities\Set;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

class CycleResource extends Resource
{
    protected static ?string $model = Cycle::class;
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedSquares2x2;
    protected static string|\UnitEnum|null $navigationGroup = 'Administration';
    protected static ?int $navigationSort = 3;
    protected static ?string $modelLabel = 'cycle';
    protected static ?string $pluralModelLabel = 'Cycles et niveaux';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'name';

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Cycle')->columns(2)->schema([
                Select::make('type')->label('Cycle')->options(CycleType::class)->required()->live()
                    ->afterStateUpdated(function (Set $set, $state): void {
                        $type = $state instanceof CycleType ? $state : CycleType::tryFrom((string) $state);
                        if ($type) {
                            $set('name', $type->getLabel());
                            $set('period_type', $type->defaultPeriodType());
                        }
                    }),
                TextInput::make('name')->label('Libellé affiché')->required(),
                Select::make('period_type')->label('Découpage de l’année')->options(PeriodType::class)->required(),
                TextInput::make('position')->label('Ordre')->numeric()->default(0),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->defaultSort('position')
            ->reorderable('position')
            ->columns([
                TextColumn::make('name')->label('Cycle')->weight('medium'),
                TextColumn::make('type')->label('Type'),
                TextColumn::make('period_type')->label('Découpage'),
                TextColumn::make('levels.name')->label('Niveaux')->listWithLineBreaks(false)->separator(' · '),
            ])
            ->recordActions([EditAction::make()]);
    }

    public static function getRelations(): array
    {
        return [LevelsRelationManager::class];
    }

    public static function getPages(): array
    {
        return [
            'index' => ListCycles::route('/'),
            'create' => CreateCycle::route('/create'),
            'edit' => EditCycle::route('/{record}/edit'),
        ];
    }
}
