<?php

namespace App\Filament\Resources\Students;

use App\Enums\Gender;
use App\Enums\StudentStatus;
use App\Filament\Resources\Students\Pages\CreateStudent;
use App\Filament\Resources\Students\Pages\EditStudent;
use App\Filament\Resources\Students\Pages\ListStudents;
use App\Filament\Resources\Students\Pages\ViewStudent;
use App\Filament\Resources\Students\RelationManagers\AuthorizedPickupsRelationManager;
use App\Filament\Resources\Students\RelationManagers\EnrolmentsRelationManager;
use App\Filament\Resources\Students\RelationManagers\GuardiansRelationManager;
use App\Filament\Resources\Students\Support\ClassOptions;
use App\Models\Student;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Actions\RestoreAction;
use Filament\Actions\ViewAction;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\Textarea;
use Filament\Forms\Components\TextInput;
use Filament\Infolists\Components\TextEntry;
use Filament\Resources\Pages\CreateRecord;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Filters\TrashedFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\SoftDeletingScope;

class StudentResource extends Resource
{
    protected static ?string $model = Student::class;
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedAcademicCap;
    protected static string|\UnitEnum|null $navigationGroup = 'Apprenants';
    protected static ?int $navigationSort = 1;
    protected static ?string $modelLabel = 'apprenant';
    protected static ?string $pluralModelLabel = 'Apprenants';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'last_name';

    public static function getRecordTitle(?Model $record): string
    {
        return $record?->full_name ?? static::getModelLabel();
    }

    public static function getGloballySearchableAttributes(): array
    {
        return ['matricule', 'first_name', 'last_name'];
    }

    public static function getGlobalSearchResultTitle(Model $record): string
    {
        return "{$record->full_name} · {$record->matricule}";
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Identité')->columns(3)->columnSpanFull()->schema([
                TextInput::make('last_name')->label('Nom')->required()->maxLength(80),
                TextInput::make('first_name')->label('Prénoms')->required()->maxLength(120),
                Select::make('gender')->label('Sexe')->options(Gender::class)->required(),
                DatePicker::make('birth_date')->label('Date de naissance')->maxDate(now())->displayFormat('d/m/Y'),
                TextInput::make('phone')->label('Téléphone de l’étudiant')->tel(),
                TextInput::make('email')->label('E-mail de l’étudiant')->email(),
                TextInput::make('birth_place')->label('Lieu de naissance'),
                TextInput::make('nationality')->label('Nationalité (code pays)')->placeholder('TG')->length(2),
            ]),
            Section::make('Scolarité')->columns(2)->columnSpanFull()->schema([
                // Only on creation: makes the first enrolment in the same step.
                Select::make('school_class_id')->label('Classe (année en cours)')
                    ->options(fn () => ClassOptions::currentYear())
                    ->searchable()
                    ->helperText('Crée l’inscription de l’année en cours. Laisser vide pour inscrire plus tard.')
                    ->rules([fn () => ClassOptions::rule(null)])
                    ->dehydrated(false)
                    ->visible(fn ($livewire) => $livewire instanceof CreateRecord),
                Select::make('status')->label('Statut')->options(StudentStatus::class)
                    ->default(StudentStatus::Active)->required(),
            ]),
            Section::make('Santé')->columnSpanFull()->collapsed()->schema([
                Textarea::make('medical_notes')->label('Allergies, traitements, informations utiles')->rows(3),
            ]),
        ]);
    }

    public static function infolist(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Dossier')->columns(4)->columnSpanFull()->schema([
                TextEntry::make('matricule')->label('Matricule')->fontFamily('mono')->copyable(),
                TextEntry::make('full_name')->label('Nom complet')->weight('medium'),
                TextEntry::make('currentEnrolment.schoolClass.name')->label('Classe')->placeholder('Non inscrit cette année'),
                TextEntry::make('status')->label('Statut')->badge(),
                TextEntry::make('gender')->label('Sexe'),
                TextEntry::make('birth_date')->label('Né(e) le')->date('d/m/Y')->placeholder('—'),
                TextEntry::make('age')->label('Âge')->suffix(' ans')->placeholder('—'),
                TextEntry::make('birth_place')->label('Lieu de naissance')->placeholder('—'),
                TextEntry::make('medical_notes')->label('Santé')->placeholder('Rien à signaler')->columnSpanFull(),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with('currentEnrolment.schoolClass'))
            ->defaultSort('last_name')
            ->columns([
                TextColumn::make('matricule')->label('Matricule')->fontFamily('mono')->copyable()->searchable()->sortable(),
                TextColumn::make('last_name')->label('Nom')->searchable()->sortable()->weight('medium'),
                TextColumn::make('first_name')->label('Prénoms')->searchable(),
                TextColumn::make('currentEnrolment.schoolClass.name')->label('Classe')->placeholder('—'),
                TextColumn::make('age')->label('Âge')->suffix(' ans')->alignEnd(),
                TextColumn::make('gender')->label('Sexe')->toggleable(isToggledHiddenByDefault: true),
                TextColumn::make('status')->label('Statut')->badge()
                    ->color(fn (StudentStatus $state) => match ($state) {
                        StudentStatus::Active => 'success',
                        StudentStatus::Suspended => 'warning',
                        default => 'gray',
                    }),
            ])
            ->filters([
                SelectFilter::make('class')->label('Classe')
                    ->options(fn () => ClassOptions::all())
                    ->query(fn (Builder $query, array $data) => $query->when(
                        $data['value'] ?? null,
                        fn ($q, $id) => $q->whereHas('enrolments', fn ($e) => $e->where('school_class_id', $id)),
                    )),
                SelectFilter::make('status')->label('Statut')->options(StudentStatus::class),
                SelectFilter::make('gender')->label('Sexe')->options(Gender::class),
                TrashedFilter::make()->label('Dossiers archivés'),
            ])
            ->recordActions([ViewAction::make(), EditAction::make(), RestoreAction::make()]);
    }

    public static function getEloquentQuery(): Builder
    {
        return parent::getEloquentQuery()->withoutGlobalScopes([SoftDeletingScope::class]);
    }

    public static function getRelations(): array
    {
        return [
            GuardiansRelationManager::class,
            EnrolmentsRelationManager::class,
            AuthorizedPickupsRelationManager::class,
            \App\Filament\Resources\Students\RelationManagers\SkillRecordsRelationManager::class,
        ];
    }

    public static function getPages(): array
    {
        return [
            'index' => ListStudents::route('/'),
            'create' => CreateStudent::route('/create'),
            'view' => ViewStudent::route('/{record}'),
            'edit' => EditStudent::route('/{record}/edit'),
        ];
    }
}
