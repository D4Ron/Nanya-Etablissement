<?php

namespace App\Filament\Resources\AdmissionApplications;

use App\Enums\AdmissionStatus;
use App\Enums\Gender;
use App\Enums\GuardianRelationship;
use App\Filament\Resources\AdmissionApplications\Pages\CreateAdmissionApplication;
use App\Filament\Resources\AdmissionApplications\Pages\EditAdmissionApplication;
use App\Filament\Resources\AdmissionApplications\Pages\ListAdmissionApplications;
use App\Models\AcademicYear;
use App\Models\AdmissionApplication;
use App\Models\Level;
use App\Models\SchoolClass;
use App\Services\Admissions\AdmissionService;
use BackedEnum;
use Filament\Actions\Action;
use Filament\Actions\ActionGroup;
use Filament\Actions\EditAction;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\Textarea;
use Filament\Forms\Components\TextInput;
use Filament\Notifications\Notification;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Components\Utilities\Get;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** F1: applications, from submission to enrolment. */
class AdmissionApplicationResource extends Resource
{
    protected static ?string $model = AdmissionApplication::class;
    protected static ?string $slug = 'admissions';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedInboxArrowDown;
    protected static string|\UnitEnum|null $navigationGroup = 'Apprenants';
    protected static ?int $navigationSort = 0;
    protected static ?string $modelLabel = 'candidature';
    protected static ?string $pluralModelLabel = 'Admissions';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'reference';

    public static function getNavigationBadge(): ?string
    {
        $open = AdmissionApplication::whereIn('status', [AdmissionStatus::Submitted, AdmissionStatus::UnderReview])->count();

        return $open ?: null;
    }

    private static function isUniversity(mixed $levelId): bool
    {
        return Level::with('cycle')->find($levelId)?->cycle->type === \App\Enums\CycleType::University;
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Candidat')->columns(2)->columnSpanFull()->schema([
                TextInput::make('last_name')->label('Nom')->required(),
                TextInput::make('first_name')->label('Prénom(s)')->required(),
                Select::make('gender')->label('Sexe')->options(Gender::class)->required(),
                DatePicker::make('birth_date')->label('Date de naissance')->maxDate(today()),
                Select::make('academic_year_id')->label('Année demandée')->relationship('academicYear', 'name')
                    ->default(fn () => AcademicYear::where('is_current', true)->value('id'))->required(),
                Select::make('level_id')->label('Niveau demandé')->required()->searchable()->live()
                    ->options(fn () => Level::with('cycle')->orderBy('position')->get()
                        ->groupBy(fn (Level $l) => $l->cycle->name)->map(fn ($g) => $g->pluck('name', 'id'))->toArray()),
                TextInput::make('phone')->label('Téléphone du candidat')->tel()->required(fn (Get $get) => self::isUniversity($get('level_id'))),
                TextInput::make('email')->label('E-mail du candidat')->email(),
                TextInput::make('previous_school')->label('Établissement précédent')->columnSpanFull(),
            ]),
            // University students are adults: no parent needed.
            Section::make('Responsable')->visible(fn (Get $get) => ! self::isUniversity($get('level_id')))->columns(2)->columnSpanFull()->schema([
                TextInput::make('guardian_name')->label('Nom complet')->required(),
                Select::make('guardian_relationship')->label('Lien')->options(GuardianRelationship::class)->default('father')->required(),
                TextInput::make('guardian_phone')->label('Téléphone')->tel()->required(),
                TextInput::make('guardian_email')->label('E-mail')->email(),
            ]),
            Section::make('Suivi du dossier')->columns(2)->columnSpanFull()->schema([
                Select::make('status')->label('Étape')->options(AdmissionStatus::class)->default(AdmissionStatus::Submitted)->required()
                    ->disableOptionWhen(fn (string $value) => $value === AdmissionStatus::Enrolled->value),
                DatePicker::make('test_on')->label('Test d’entrée le'),
                TextInput::make('test_score')->label('Note au test (/20)')->numeric()->minValue(0)->maxValue(20),
                Textarea::make('notes')->label('Notes internes')->rows(3)->columnSpanFull(),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['level', 'student']))
            ->defaultSort('created_at', 'desc')
            ->columns([
                TextColumn::make('reference')->label('Réf.')->fontFamily('mono')->searchable(),
                TextColumn::make('full_name')->label('Candidat')->weight('medium')
                    ->searchable(query: fn (Builder $query, string $search) => $query->where(fn ($q) => $q->whereLike('last_name', "%{$search}%")->orWhereLike('first_name', "%{$search}%"))),
                TextColumn::make('level.name')->label('Niveau'),
                TextColumn::make('contact')->label('Contact')->getStateUsing(fn (AdmissionApplication $record) => $record->phone ?? $record->guardian_phone)->description(fn (AdmissionApplication $record) => $record->guardian_name),
                TextColumn::make('file')->label('Dossier')->getStateUsing(fn (AdmissionApplication $record) => ($n = $record->missingDocuments()->count()) ? "{$n} pièce(s) manquante(s)" : 'Complet')->color(fn ($state) => $state === 'Complet' ? 'success' : 'danger'),
                TextColumn::make('test_score')->label('Test')->placeholder('—')->suffix('/20')->alignEnd(),
                TextColumn::make('status')->label('Étape')->badge(),
                TextColumn::make('created_at')->label('Reçu le')->date('d/m/Y')->sortable(),
            ])
            ->filters([
                SelectFilter::make('status')->label('Étape')->options(AdmissionStatus::class)->multiple(),
                SelectFilter::make('level_id')->label('Niveau')->relationship('level', 'name'),
            ])
            ->recordActions([
                Action::make('documents')->label('Pièces')->icon(Heroicon::OutlinedPaperClip)->color('gray')
                    ->authorize('update')
                    ->visible(fn (AdmissionApplication $record) => $record->requiredDocuments()->isNotEmpty())
                    ->modalDescription('Cochez les pièces remises par le candidat.')
                    ->fillForm(fn (AdmissionApplication $record) => ['documents' => $record->documents()->pluck('required_documents.id')->all()])
                    ->schema(fn (AdmissionApplication $record) => [
                        \Filament\Forms\Components\CheckboxList::make('documents')->hiddenLabel()
                            ->options($record->requiredDocuments()->mapWithKeys(fn ($d) => [$d->id => $d->name.($d->is_mandatory ? '' : ' (facultatif)')])),
                    ])
                    ->action(fn (AdmissionApplication $record, array $data) => $record->documents()->sync($data['documents'] ?? [])),
                Action::make('enrol')->label('Inscrire')->icon(Heroicon::OutlinedCheckCircle)->color('success')
                    ->visible(fn (AdmissionApplication $record) => $record->status === AdmissionStatus::Accepted && $record->missingDocuments()->isEmpty())
                    ->authorize(fn () => auth()->user()->can('create', \App\Models\Student::class))
                    ->modalDescription('Crée la fiche élève, le responsable (ou réutilise celui de la fratrie) et l’inscription dans la classe choisie.')
                    ->schema(fn (AdmissionApplication $record) => [
                        Select::make('school_class_id')->label('Classe')->required()
                            ->options(SchoolClass::where('level_id', $record->level_id)->where('academic_year_id', $record->academic_year_id)->orderBy('name')->pluck('name', 'id')),
                    ])
                    ->action(function (AdmissionApplication $record, array $data, AdmissionService $admissions): void {
                        $student = $admissions->enrol($record, SchoolClass::findOrFail($data['school_class_id']));
                        Notification::make()->title("{$student->full_name} est inscrit(e)")->body("Matricule {$student->matricule}")->success()->send();
                    }),
                ActionGroup::make([
                    ...collect([AdmissionStatus::UnderReview, AdmissionStatus::TestScheduled, AdmissionStatus::Accepted, AdmissionStatus::Waitlisted, AdmissionStatus::Rejected])
                        ->map(fn (AdmissionStatus $status) => Action::make('to_'.$status->value)->label($status->getLabel())
                            ->visible(fn (AdmissionApplication $record) => ! in_array($record->status, [$status, AdmissionStatus::Enrolled], true))
                            ->authorize('update')
                            ->action(fn (AdmissionApplication $record) => $record->update(['status' => $status])))
                        ->all(),
                ])->label('Changer l’étape')->icon(Heroicon::OutlinedArrowsRightLeft),
                EditAction::make(),
            ]);
    }

    public static function getPages(): array
    {
        return ['index' => ListAdmissionApplications::route('/'), 'create' => CreateAdmissionApplication::route('/create'), 'edit' => EditAdmissionApplication::route('/{record}/edit')];
    }
}
