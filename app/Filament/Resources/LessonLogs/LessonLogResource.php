<?php

namespace App\Filament\Resources\LessonLogs;

use App\Filament\Resources\LessonLogs\Pages\CreateLessonLog;
use App\Filament\Resources\LessonLogs\Pages\EditLessonLog;
use App\Filament\Resources\LessonLogs\Pages\ListLessonLogs;
use App\Filament\Shared\Options;
use App\Models\LessonLog;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\Textarea;
use Filament\Forms\Components\TextInput;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** D3: cahier de texte. */
class LessonLogResource extends Resource
{
    protected static ?string $model = LessonLog::class;
    protected static ?string $slug = 'cahier-de-texte';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedBookmarkSquare;
    protected static string|\UnitEnum|null $navigationGroup = 'Pédagogie';
    protected static ?int $navigationSort = 5;
    protected static ?string $modelLabel = 'séance';
    protected static ?string $pluralModelLabel = 'Cahier de texte';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'title';

    public static function formSchema(?int $staffProfileId = null): array
    {
        return [
            Section::make('Séance')->columns(2)->columnSpanFull()->schema([
                Select::make('teaching_assignment_id')->label('Cours')->options(fn () => Options::assignments($staffProfileId))->searchable()->required(),
                DatePicker::make('taught_on')->label('Date')->default(today())->maxDate(today())->required(),
                TextInput::make('title')->label('Titre de la leçon')->required()->columnSpanFull(),
                Textarea::make('content')->label('Contenu')->rows(4)->columnSpanFull(),
            ]),
            Section::make('Travail à faire')->columns(2)->columnSpanFull()->schema([
                Textarea::make('homework')->label('Consignes')->rows(2),
                DatePicker::make('homework_due_on')->label('Pour le')->afterOrEqual('taught_on'),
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
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['assignment.subject', 'assignment.schoolClass', 'author']))
            ->defaultSort('taught_on', 'desc')
            ->columns([
                TextColumn::make('taught_on')->label('Date')->date('d/m/Y')->sortable(),
                TextColumn::make('assignment.schoolClass.name')->label('Classe'),
                TextColumn::make('assignment.subject.name')->label('Matière'),
                TextColumn::make('title')->label('Leçon')->weight('medium')->searchable()->wrap(),
                TextColumn::make('homework_due_on')->label('Devoir pour le')->date('d/m/Y')->placeholder('—'),
                TextColumn::make('author.name')->label('Par')->toggleable(isToggledHiddenByDefault: true),
            ])
            ->filters([
                SelectFilter::make('class')->label('Classe')->options(fn () => Options::currentClasses())
                    ->query(fn (Builder $query, array $data) => $query->when($data['value'] ?? null,
                        fn ($query, $id) => $query->whereHas('assignment', fn ($a) => $a->where('school_class_id', $id)))),
            ])
            ->recordActions([EditAction::make()]);
    }

    public static function getPages(): array
    {
        return ['index' => ListLessonLogs::route('/'), 'create' => CreateLessonLog::route('/create'), 'edit' => EditLessonLog::route('/{record}/edit')];
    }
}
