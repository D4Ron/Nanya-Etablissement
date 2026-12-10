<?php

namespace App\Filament\Resources\Assessments;

use App\Enums\AssessmentType;
use App\Filament\Resources\Assessments\Pages\CreateAssessment;
use App\Filament\Resources\Assessments\Pages\EditAssessment;
use App\Filament\Resources\Assessments\Pages\ListAssessments;
use App\Filament\Shared\GradeActions;
use App\Filament\Shared\Options;
use App\Models\Assessment;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\IconColumn;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Filters\TernaryFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** D5: assessments and grade entry. */
class AssessmentResource extends Resource
{
    protected static ?string $model = Assessment::class;
    protected static ?string $slug = 'evaluations';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedDocumentCheck;
    protected static string|\UnitEnum|null $navigationGroup = 'Pédagogie';
    protected static ?int $navigationSort = 6;
    protected static ?string $modelLabel = 'évaluation';
    protected static ?string $pluralModelLabel = 'Évaluations et notes';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'title';

    public static function formSchema(?int $staffProfileId = null): array
    {
        return [
            Section::make('Évaluation')->columns(2)->columnSpanFull()->schema([
                Select::make('teaching_assignment_id')->label('Cours')->options(fn () => Options::assignments($staffProfileId))->searchable()->required(),
                Select::make('academic_period_id')->label('Période')->options(fn () => Options::currentPeriods())->default(fn () => Options::currentPeriodId())->required(),
                TextInput::make('title')->label('Intitulé')->placeholder('Devoir n°2 — fractions')->required(),
                Select::make('type')->label('Type')->options(AssessmentType::class)->default(AssessmentType::Homework)->required(),
                DatePicker::make('held_on')->label('Date')->default(today())->required(),
                TextInput::make('max_score')->label('Noté sur')->numeric()->default(20)->minValue(1)->maxValue(100)->required(),
                TextInput::make('weight')->label('Poids dans la moyenne')->numeric()->default(1)->minValue(0.25)->maxValue(10)->step(0.25)->required()
                    ->helperText('Une composition compte souvent double (poids 2).'),
            ]),
        ];
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components(static::formSchema());
    }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['assignment.subject', 'assignment.schoolClass', 'period'])->withCount('grades')->withAvg('grades', 'score'))
            ->defaultSort('held_on', 'desc')
            ->columns([
                TextColumn::make('held_on')->label('Date')->date('d/m/Y')->sortable(),
                TextColumn::make('assignment.schoolClass.name')->label('Classe'),
                TextColumn::make('assignment.subject.name')->label('Matière'),
                TextColumn::make('title')->label('Évaluation')->weight('medium')->searchable(),
                TextColumn::make('type')->label('Type')->toggleable(),
                TextColumn::make('period.name')->label('Période')->toggleable(isToggledHiddenByDefault: true),
                TextColumn::make('grades_count')->label('Copies')->alignEnd(),
                TextColumn::make('grades_avg_score')->label('Moyenne')->alignEnd()
                    ->formatStateUsing(fn ($state, Assessment $record) => $state === null ? '—' : number_format($state, 2, ',', '')."/{$record->max_score}"),
                IconColumn::make('published_at')->label('Publiée')->boolean()->getStateUsing(fn (Assessment $record) => $record->isPublished()),
            ])
            ->filters([
                SelectFilter::make('class')->label('Classe')->options(fn () => Options::currentClasses())
                    ->query(fn (Builder $query, array $data) => $query->when($data['value'] ?? null,
                        fn ($query, $id) => $query->whereHas('assignment', fn ($a) => $a->where('school_class_id', $id)))),
                SelectFilter::make('academic_period_id')->label('Période')->options(fn () => Options::currentPeriods()),
                TernaryFilter::make('published_at')->label('Publiée')->nullable(),
            ])
            ->recordActions([GradeActions::enter(), GradeActions::publish(), EditAction::make()]);
    }

    public static function getPages(): array
    {
        return ['index' => ListAssessments::route('/'), 'create' => CreateAssessment::route('/create'), 'edit' => EditAssessment::route('/{record}/edit')];
    }
}
