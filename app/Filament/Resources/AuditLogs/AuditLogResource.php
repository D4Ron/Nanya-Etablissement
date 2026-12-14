<?php

namespace App\Filament\Resources\AuditLogs;

use App\Filament\Resources\AuditLogs\Pages\ListAuditLogs;
use App\Models\AuditLog;
use BackedEnum;
use Filament\Actions\ViewAction;
use Filament\Infolists\Components\KeyValueEntry;
use Filament\Infolists\Components\TextEntry;
use Filament\Resources\Resource;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** Read-only trail of every change made in the establishment. */
class AuditLogResource extends Resource
{
    protected static ?string $model = AuditLog::class;
    protected static ?string $slug = 'journal';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedFingerPrint;
    protected static string|\UnitEnum|null $navigationGroup = 'Administration';
    protected static ?int $navigationSort = 99;
    protected static ?string $modelLabel = 'entrée du journal';
    protected static ?string $pluralModelLabel = 'Journal d’activité';
    protected static bool $hasTitleCaseModelLabel = false;

    public const EVENTS = ['created' => 'Création', 'updated' => 'Modification', 'deleted' => 'Suppression', 'anonymized' => 'Anonymisation'];

    public static function label(string $type): string
    {
        $labels = [
            'Student' => 'Élève', 'Guardian' => 'Responsable', 'Enrolment' => 'Inscription', 'SchoolClass' => 'Classe',
            'Grade' => 'Note', 'Assessment' => 'Évaluation', 'AttendanceRecord' => 'Présence', 'Invoice' => 'Facture',
            'Payment' => 'Paiement', 'FeeItem' => 'Frais', 'AdmissionApplication' => 'Candidature', 'YearDecision' => 'Décision',
            'TimetableSlot' => 'Créneau', 'TeachingAssignment' => 'Enseignement', 'StaffProfile' => 'Enseignant', 'User' => 'Compte',
        ];

        return $labels[class_basename($type)] ?? class_basename($type);
    }

    public static function infolist(Schema $schema): Schema
    {
        return $schema->components([
            TextEntry::make('created_at')->label('Quand')->dateTime('d/m/Y H:i:s'),
            TextEntry::make('user.name')->label('Qui')->placeholder('Système'),
            TextEntry::make('event')->label('Action')->formatStateUsing(fn ($state) => self::EVENTS[$state] ?? $state),
            TextEntry::make('auditable_type')->label('Objet')->formatStateUsing(fn ($state, AuditLog $record) => self::label($state).' #'.$record->auditable_id),
            TextEntry::make('ip')->label('Adresse IP')->placeholder('—'),
            KeyValueEntry::make('changes')->label('Valeurs')->columnSpanFull()
                ->getStateUsing(fn (AuditLog $record) => collect($record->changes ?? [])->map(fn ($v) => is_array($v) ? json_encode($v, JSON_UNESCAPED_UNICODE) : (string) $v)->all()),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with('user'))
            ->defaultSort('created_at', 'desc')
            ->columns([
                TextColumn::make('created_at')->label('Quand')->dateTime('d/m/Y H:i')->sortable(),
                TextColumn::make('user.name')->label('Qui')->placeholder('Système'),
                TextColumn::make('event')->label('Action')->badge()
                    ->formatStateUsing(fn ($state) => self::EVENTS[$state] ?? $state)
                    ->color(fn ($state) => ['created' => 'success', 'updated' => 'gray', 'deleted' => 'danger'][$state] ?? 'gray'),
                TextColumn::make('auditable_type')->label('Objet')->formatStateUsing(fn ($state, AuditLog $record) => self::label($state).' #'.$record->auditable_id),
                TextColumn::make('changes')->label('Champs')->limit(60)
                    ->formatStateUsing(fn (AuditLog $record) => implode(', ', array_keys($record->changes ?? []))),
            ])
            ->filters([
                SelectFilter::make('event')->label('Action')->options(self::EVENTS),
                SelectFilter::make('user_id')->label('Qui')->relationship('user', 'name'),
            ])
            ->recordActions([ViewAction::make()]);
    }

    public static function getPages(): array
    {
        return ['index' => ListAuditLogs::route('/')];
    }
}
