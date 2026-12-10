<?php

namespace App\Filament\Resources\Subjects;

use App\Filament\Resources\Subjects\Pages\CreateSubject;
use App\Filament\Resources\Subjects\Pages\EditSubject;
use App\Filament\Resources\Subjects\Pages\ListSubjects;
use App\Filament\Resources\Subjects\RelationManagers\CurriculumRelationManager;
use App\Models\Subject;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Forms\Components\TextInput;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

class SubjectResource extends Resource
{
    protected static ?string $model = Subject::class;
    protected static ?string $slug = 'matieres';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedBookOpen;
    protected static string|\UnitEnum|null $navigationGroup = 'Pédagogie';
    protected static ?int $navigationSort = 1;
    protected static ?string $modelLabel = 'matière';
    protected static ?string $pluralModelLabel = 'Matières et programmes';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'name';

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Matière')->columns(2)->columnSpanFull()->schema([
                TextInput::make('name')->label('Nom')->required()->maxLength(80),
                TextInput::make('code')->label('Code')->maxLength(16),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->defaultSort('name')
            ->columns([
                TextColumn::make('name')->label('Matière')->searchable()->weight('medium'),
                TextColumn::make('code')->label('Code')->fontFamily('mono'),
                TextColumn::make('curriculum_count')->counts('curriculum')->label('Niveaux')->alignEnd(),
                TextColumn::make('teachers_count')->counts('teachers')->label('Enseignants')->alignEnd(),
            ])
            ->recordActions([EditAction::make()]);
    }

    public static function getRelations(): array
    {
        return [CurriculumRelationManager::class];
    }

    public static function getPages(): array
    {
        return ['index' => ListSubjects::route('/'), 'create' => CreateSubject::route('/create'), 'edit' => EditSubject::route('/{record}/edit')];
    }
}
