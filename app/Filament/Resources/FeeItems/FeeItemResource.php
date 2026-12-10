<?php

namespace App\Filament\Resources\FeeItems;

use App\Filament\Resources\FeeItems\Pages\CreateFeeItem;
use App\Filament\Resources\FeeItems\Pages\EditFeeItem;
use App\Filament\Resources\FeeItems\Pages\ListFeeItems;
use App\Models\AcademicYear;
use App\Models\FeeItem;
use App\Models\Level;
use BackedEnum;
use Filament\Actions\DeleteAction;
use Filament\Actions\EditAction;
use Filament\Facades\Filament;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Forms\Components\Toggle;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\IconColumn;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** E1: the fee schedule, per year and level (or for every level). */
class FeeItemResource extends Resource
{
    protected static ?string $model = FeeItem::class;
    protected static ?string $slug = 'frais';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedTag;
    protected static string|\UnitEnum|null $navigationGroup = 'Finances';
    protected static ?int $navigationSort = 3;
    protected static ?string $modelLabel = 'frais';
    protected static ?string $pluralModelLabel = 'Grille des frais';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'name';

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Frais')->columns(2)->columnSpanFull()->schema([
                TextInput::make('name')->label('Libellé')->placeholder('Scolarité — 1re tranche')->required(),
                TextInput::make('amount')->label('Montant')->numeric()->minValue(0)->required()
                    ->suffix(fn () => Filament::getTenant()->country->currency_symbol),
                Select::make('academic_year_id')->label('Année')->relationship('academicYear', 'name')
                    ->default(fn () => AcademicYear::where('is_current', true)->value('id'))->required(),
                Select::make('level_id')->label('Niveau')->placeholder('Tous les niveaux')
                    ->options(fn () => Level::with('cycle')->orderBy('position')->get()
                        ->groupBy(fn (Level $l) => $l->cycle->name)->map(fn ($g) => $g->pluck('name', 'id'))->toArray()),
                Select::make('programme_id')->label('Filière')->searchable()
                    ->visible(fn () => \Filament\Facades\Filament::getTenant()->isUniversity())
                    ->options(fn () => \App\Models\Programme::with('department.faculty')->get()
                        ->groupBy(fn ($p) => $p->department->faculty->name)->map(fn ($g) => $g->pluck('name', 'id'))->toArray()),
                DatePicker::make('due_on')->label('Échéance'),
                TextInput::make('decision_ref')->label('Décision')->placeholder('Décision rectorale n° …'),
                Toggle::make('is_mandatory')->label('Obligatoire (facturé à tous)')->default(true)->inline(false),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        $money = fn ($state) => Filament::getTenant()->country->formatMoney((float) $state);

        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['level', 'academicYear']))
            ->defaultSort('due_on')
            ->columns([
                TextColumn::make('name')->label('Libellé')->weight('medium')->searchable(),
                TextColumn::make('level.name')->label('Niveau')->placeholder('Tous'),
                TextColumn::make('programme.name')->label('Filière')->placeholder('Toutes')->visible(fn () => Filament::getTenant()->isUniversity()),
                TextColumn::make('amount')->label('Montant')->alignEnd()->formatStateUsing($money),
                TextColumn::make('due_on')->label('Échéance')->date('d/m/Y')->placeholder('—')->sortable(),
                IconColumn::make('is_mandatory')->label('Obligatoire')->boolean(),
                TextColumn::make('academicYear.name')->label('Année')->toggleable(isToggledHiddenByDefault: true),
            ])
            ->filters([
                SelectFilter::make('academic_year_id')->label('Année')->relationship('academicYear', 'name')
                    ->default(fn () => AcademicYear::where('is_current', true)->value('id')),
                SelectFilter::make('level_id')->label('Niveau')->relationship('level', 'name'),
            ])
            ->recordActions([EditAction::make(), DeleteAction::make()]);
    }

    public static function getPages(): array
    {
        return ['index' => ListFeeItems::route('/'), 'create' => CreateFeeItem::route('/create'), 'edit' => EditFeeItem::route('/{record}/edit')];
    }
}
