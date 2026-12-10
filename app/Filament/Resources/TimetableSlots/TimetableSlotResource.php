<?php

namespace App\Filament\Resources\TimetableSlots;

use App\Filament\Resources\TimetableSlots\Pages\CreateTimetableSlot;
use App\Filament\Resources\TimetableSlots\Pages\EditTimetableSlot;
use App\Filament\Resources\TimetableSlots\Pages\ListTimetableSlots;
use App\Filament\Shared\Options;
use App\Models\TimetableSlot;
use BackedEnum;
use Filament\Actions\DeleteAction;
use Filament\Actions\EditAction;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TimePicker;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** D2: weekly timetable, entered by hand, with clash detection (class, teacher, room). */
class TimetableSlotResource extends Resource
{
    protected static ?string $model = TimetableSlot::class;
    protected static ?string $slug = 'creneaux';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedClock;
    protected static string|\UnitEnum|null $navigationGroup = 'Pédagogie';
    protected static ?int $navigationSort = 4;
    protected static ?string $modelLabel = 'créneau';
    protected static ?string $pluralModelLabel = 'Créneaux de cours';
    protected static bool $hasTitleCaseModelLabel = false;

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Créneau')->columns(2)->columnSpanFull()
                ->description('Un conflit (classe, enseignant ou salle déjà pris) est refusé à l’enregistrement.')
                ->schema([
                    Select::make('teaching_assignment_id')->label('Cours (classe — matière)')->options(fn () => Options::assignments())->searchable()->required()->columnSpanFull(),
                    Select::make('weekday')->label('Jour')->options(TimetableSlot::DAYS)->required(),
                    Select::make('room_id')->label('Salle')->relationship('room', 'name')->preload(),
                    TimePicker::make('starts_at')->label('Début')->seconds(false)->required(),
                    TimePicker::make('ends_at')->label('Fin')->seconds(false)->required()->after('starts_at'),
                ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['assignment.subject', 'assignment.schoolClass', 'assignment.teacher.user', 'room']))
            ->defaultSort(fn (Builder $query) => $query->orderBy('weekday')->orderBy('starts_at'))
            ->columns([
                TextColumn::make('day_name')->label('Jour'),
                TextColumn::make('hours')->label('Heures')->fontFamily('mono'),
                TextColumn::make('assignment.schoolClass.name')->label('Classe')->weight('medium'),
                TextColumn::make('assignment.subject.name')->label('Matière'),
                TextColumn::make('assignment.teacher.user.name')->label('Enseignant')->placeholder('À pourvoir'),
                TextColumn::make('room.name')->label('Salle')->placeholder('—'),
            ])
            ->filters([
                SelectFilter::make('class')->label('Classe')->options(fn () => Options::currentClasses())
                    ->query(fn (Builder $query, array $data) => $query->when($data['value'] ?? null,
                        fn ($query, $id) => $query->whereHas('assignment', fn ($a) => $a->where('school_class_id', $id)))),
                SelectFilter::make('weekday')->label('Jour')->options(TimetableSlot::DAYS),
                SelectFilter::make('room_id')->label('Salle')->relationship('room', 'name'),
            ])
            ->recordActions([EditAction::make(), DeleteAction::make()]);
    }

    public static function getPages(): array
    {
        return ['index' => ListTimetableSlots::route('/'), 'create' => CreateTimetableSlot::route('/create'), 'edit' => EditTimetableSlot::route('/{record}/edit')];
    }
}
