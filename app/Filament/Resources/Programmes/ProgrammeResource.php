<?php

namespace App\Filament\Resources\Programmes;

use App\Filament\Resources\Programmes\Pages\CreateProgramme;
use App\Filament\Resources\Programmes\Pages\EditProgramme;
use App\Filament\Resources\Programmes\Pages\ListProgrammes;
use App\Models\Department;
use App\Models\Programme;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Facades\Filament;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;

/** Programmes ("filières") of the university. */
class ProgrammeResource extends Resource
{
    protected static ?string $model = Programme::class;

    protected static ?string $slug = 'filieres';

    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedRectangleStack;

    protected static string|\UnitEnum|null $navigationGroup = 'Administration';

    protected static ?int $navigationSort = 7;

    protected static ?string $modelLabel = 'filière';

    protected static ?string $pluralModelLabel = 'Filières';

    protected static bool $hasTitleCaseModelLabel = false;

    protected static ?string $recordTitleAttribute = 'name';

    /** Only where there is a university cycle. */
    public static function shouldRegisterNavigation(): bool
    {
        return (Filament::getTenant()?->isUniversity() ?? false) && parent::shouldRegisterNavigation();
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make()->columns(2)->columnSpanFull()->schema([
                TextInput::make('name')->label('Nom')->required(),
                TextInput::make('code')->label('Sigle')->maxLength(16),
                Select::make('department_id')->label('Département')->required()->searchable()
                    ->options(fn () => Department::with('faculty')->get()->groupBy(fn (Department $d) => $d->faculty->name)->map(fn ($g) => $g->pluck('name', 'id'))->toArray()),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->columns([
                TextColumn::make('name')->label('Filière')->searchable()->weight('medium'),
                TextColumn::make('department.name')->label('Département'),
                TextColumn::make('department.faculty.name')->label('Faculté'),
                TextColumn::make('students')->label('Étudiants')->alignEnd()->getStateUsing(fn (Programme $record) => $record->schoolClasses()
                    ->whereHas('academicYear', fn ($query) => $query->where('is_current', true))->withCount('activeEnrolments')->get()->sum('active_enrolments_count')),
            ])
            ->filters([
                SelectFilter::make('faculty')->label('Faculté')->relationship('department.faculty', 'name'),
            ])
            ->recordActions([EditAction::make()]);
    }

    public static function getPages(): array
    {
        return ['index' => ListProgrammes::route('/'), 'create' => CreateProgramme::route('/create'), 'edit' => EditProgramme::route('/{record}/edit')];
    }
}
