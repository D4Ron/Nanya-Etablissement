<?php

namespace App\Filament\Resources\AttendanceRecords;

use App\Enums\AttendanceStatus;
use App\Filament\Resources\AttendanceRecords\Pages\ListAttendanceRecords;
use App\Filament\Shared\Options;
use App\Models\AttendanceRecord;
use BackedEnum;
use Filament\Actions\Action;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\TextInput;
use Filament\Resources\Resource;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\IconColumn;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\Filter;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Filters\TernaryFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** D4: absences and lateness. The roll call itself is taken from the class list ("Faire l’appel"). */
class AttendanceRecordResource extends Resource
{
    protected static ?string $model = AttendanceRecord::class;
    protected static ?string $slug = 'presences';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedClipboardDocumentCheck;
    protected static string|\UnitEnum|null $navigationGroup = 'Vie scolaire';
    protected static ?int $navigationSort = 1;
    protected static ?string $modelLabel = 'présence';
    protected static ?string $pluralModelLabel = 'Absences et retards';
    protected static bool $hasTitleCaseModelLabel = false;

    public static function canCreate(): bool { return false; }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['student', 'schoolClass', 'slot.assignment.subject']))
            ->defaultSort('date', 'desc')
            ->columns([
                TextColumn::make('date')->label('Date')->date('d/m/Y')->sortable(),
                TextColumn::make('student.full_name')->label('Élève')->weight('medium')
                    ->searchable(query: fn (Builder $query, string $search) => $query->whereHas('student', fn ($s) => $s->whereLike('last_name', "%{$search}%")->orWhereLike('first_name', "%{$search}%"))),
                TextColumn::make('schoolClass.name')->label('Classe'),
                TextColumn::make('status')->label('Statut')->badge(),
                TextColumn::make('minutes_late')->label('Retard')->suffix(' min')->placeholder('—'),
                TextColumn::make('reason')->label('Motif')->placeholder('—')->wrap(),
                IconColumn::make('is_justified')->label('Justifié')->boolean(),
            ])
            ->filters([
                SelectFilter::make('status')->label('Statut')->options(AttendanceStatus::class)
                    ->default(AttendanceStatus::Absent->value),
                SelectFilter::make('school_class_id')->label('Classe')->options(fn () => Options::currentClasses()),
                TernaryFilter::make('is_justified')->label('Justifié'),
                Filter::make('period')->schema([
                    DatePicker::make('from')->label('Du'),
                    DatePicker::make('until')->label('Au'),
                ])->query(fn (Builder $query, array $data) => $query
                    ->when($data['from'] ?? null, fn ($q, $d) => $q->whereDate('date', '>=', $d))
                    ->when($data['until'] ?? null, fn ($q, $d) => $q->whereDate('date', '<=', $d))),
            ])
            ->recordActions([
                Action::make('justify')->label('Justifier')->icon(Heroicon::OutlinedCheckBadge)
                    ->visible(fn (AttendanceRecord $record) => ! $record->is_justified && $record->status !== AttendanceStatus::Present)
                    ->authorize('update')
                    ->schema([TextInput::make('reason')->label('Motif')->required()->placeholder('Certificat médical, convocation…')])
                    ->action(fn (AttendanceRecord $record, array $data) => $record->update([
                        'is_justified' => true, 'reason' => $data['reason'], 'status' => $record->status === AttendanceStatus::Absent ? AttendanceStatus::Excused : $record->status,
                    ])),
            ]);
    }

    public static function getPages(): array
    {
        return ['index' => ListAttendanceRecords::route('/')];
    }
}
