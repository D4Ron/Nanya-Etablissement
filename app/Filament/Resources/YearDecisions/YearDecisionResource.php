<?php

namespace App\Filament\Resources\YearDecisions;

use App\Enums\YearDecisionType;
use App\Filament\Resources\YearDecisions\Pages\ListYearDecisions;
use App\Filament\Shared\Options;
use App\Models\YearDecision;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Resources\Resource;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** D7: end-of-year decisions. Proposed from the annual average, confirmed or changed by the council. */
class YearDecisionResource extends Resource
{
    protected static ?string $model = YearDecision::class;
    protected static ?string $slug = 'decisions';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedScale;
    protected static string|\UnitEnum|null $navigationGroup = 'Pédagogie';
    protected static ?int $navigationSort = 7;
    protected static ?string $modelLabel = 'décision';
    protected static ?string $pluralModelLabel = 'Décisions de fin d’année';
    protected static bool $hasTitleCaseModelLabel = false;

    public static function canCreate(): bool { return false; }

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Select::make('decision')->label('Décision')->options(YearDecisionType::class)->required(),
            TextInput::make('notes')->label('Observation')->maxLength(255),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['enrolment.student', 'enrolment.schoolClass']))
            ->defaultSort('rank')
            ->columns([
                TextColumn::make('enrolment.schoolClass.name')->label('Classe'),
                TextColumn::make('rank')->label('Rang')->alignEnd(),
                TextColumn::make('enrolment.student.full_name')->label('Élève')->weight('medium'),
                TextColumn::make('annual_average')->label('Moyenne annuelle')->alignEnd()->placeholder('—')
                    ->formatStateUsing(fn ($state) => number_format($state, 2, ',', '')),
                TextColumn::make('decision')->label('Décision')->badge(),
                TextColumn::make('notes')->label('Observation')->placeholder('—')->toggleable(),
            ])
            ->filters([
                SelectFilter::make('class')->label('Classe')->options(fn () => Options::currentClasses())
                    ->query(fn (Builder $query, array $data) => $query->when($data['value'] ?? null,
                        fn ($query, $id) => $query->whereHas('enrolment', fn ($e) => $e->where('school_class_id', $id)))),
                SelectFilter::make('decision')->label('Décision')->options(YearDecisionType::class),
            ])
            ->recordActions([EditAction::make()->modalWidth('md')
                // Marks the decision as the council's own: recalculating keeps it.
                ->mutateDataUsing(fn (array $data) => $data + ['decided_by' => auth()->id()])]);
    }

    public static function getPages(): array
    {
        return ['index' => ListYearDecisions::route('/')];
    }
}
