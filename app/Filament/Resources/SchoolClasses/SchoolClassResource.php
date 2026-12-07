<?php

namespace App\Filament\Resources\SchoolClasses;

use App\Filament\Resources\SchoolClasses\Pages\CreateSchoolClass;
use App\Filament\Resources\SchoolClasses\Pages\EditSchoolClass;
use App\Filament\Resources\SchoolClasses\Pages\ListSchoolClasses;
use App\Models\AcademicYear;
use App\Models\Level;
use App\Models\SchoolClass;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Components\Utilities\Get;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

class SchoolClassResource extends Resource
{
    protected static ?string $model = SchoolClass::class;
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedUserGroup;
    protected static string|\UnitEnum|null $navigationGroup = 'Administration';
    protected static ?int $navigationSort = 4;
    protected static ?string $modelLabel = 'classe';
    protected static ?string $pluralModelLabel = 'Classes';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'name';

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Classe')->columns(2)->schema([
                Select::make('academic_year_id')->label('Année scolaire')
                    ->relationship('academicYear', 'name')
                    ->default(fn () => AcademicYear::where('is_current', true)->value('id'))
                    ->required(),
                Select::make('level_id')->label('Niveau')
                    ->options(fn () => Level::with('cycle')->orderBy('position')->get()
                        ->groupBy(fn (Level $l) => $l->cycle->name)
                        ->map(fn ($levels) => $levels->pluck('name', 'id'))
                        ->toArray())
                    ->searchable()
                    ->required(),
                TextInput::make('name')->label('Nom de la classe')->placeholder('3ème A')->required(),
                TextInput::make('capacity')->label('Capacité')->numeric()->minValue(1),
                Select::make('campus_id')->label('Campus')->relationship('campus', 'name')->required()->live()->preload(),
                Select::make('room_id')->label('Salle principale')
                    ->relationship('room', 'name', fn (Builder $query, Get $get) => $query->where('campus_id', $get('campus_id')))
                    ->preload(),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['level.cycle', 'campus', 'room'])->withCount('activeEnrolments'))
            ->defaultSort('name')
            ->columns([
                TextColumn::make('name')->label('Classe')->searchable()->weight('medium'),
                TextColumn::make('level.cycle.name')->label('Cycle'),
                TextColumn::make('level.name')->label('Niveau'),
                TextColumn::make('campus.name')->label('Campus'),
                TextColumn::make('room.name')->label('Salle')->placeholder('—'),
                TextColumn::make('active_enrolments_count')->label('Effectif')->alignEnd()
                    ->formatStateUsing(fn ($state, SchoolClass $record) => $record->capacity ? "{$state} / {$record->capacity}" : (string) $state),
                TextColumn::make('academicYear.name')->label('Année')->toggleable(isToggledHiddenByDefault: true),
            ])
            ->filters([
                SelectFilter::make('academic_year_id')->label('Année scolaire')->relationship('academicYear', 'name')
                    ->default(fn () => AcademicYear::where('is_current', true)->value('id')),
                SelectFilter::make('campus_id')->label('Campus')->relationship('campus', 'name'),
                SelectFilter::make('cycle')->label('Cycle')
                    ->relationship('level.cycle', 'name'),
            ])
            ->recordActions([EditAction::make()]);
    }

    public static function getPages(): array
    {
        return [
            'index' => ListSchoolClasses::route('/'),
            'create' => CreateSchoolClass::route('/create'),
            'edit' => EditSchoolClass::route('/{record}/edit'),
        ];
    }
}
