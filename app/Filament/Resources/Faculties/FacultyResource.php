<?php

namespace App\Filament\Resources\Faculties;

use App\Filament\Resources\Faculties\Pages\CreateFaculty;
use App\Filament\Resources\Faculties\Pages\EditFaculty;
use App\Filament\Resources\Faculties\Pages\ListFaculties;
use App\Filament\Resources\Faculties\RelationManagers\DepartmentsRelationManager;
use App\Models\Faculty;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Facades\Filament;
use Filament\Forms\Components\TextInput;
use Filament\Forms\Components\Toggle;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\IconColumn;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

/** University structure: faculties and their departments. */
class FacultyResource extends Resource
{
    protected static ?string $model = Faculty::class;

    protected static ?string $slug = 'facultes';

    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedBuildingLibrary;

    protected static string|\UnitEnum|null $navigationGroup = 'Administration';

    protected static ?int $navigationSort = 6;

    protected static ?string $modelLabel = 'faculté';

    protected static ?string $pluralModelLabel = 'Facultés et départements';

    protected static bool $hasTitleCaseModelLabel = false;

    protected static ?string $recordTitleAttribute = 'name';

    /** Only where there is a university cycle. */
    public static function shouldRegisterNavigation(): bool
    {
        return (Filament::getTenant()?->isUniversity() ?? false) && parent::shouldRegisterNavigation();
    }

    public static function getRelations(): array
    {
        return [DepartmentsRelationManager::class];
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make()->columns(2)->columnSpanFull()->schema([
                TextInput::make('name')->label('Nom')->required(),
                TextInput::make('code')->label('Sigle')->maxLength(16),
                Toggle::make('is_affiliated')->label('Faculté affiliée'),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->columns([
                TextColumn::make('name')->label('Faculté')->searchable()->weight('medium'),
                TextColumn::make('code')->label('Sigle'),
                TextColumn::make('departments.name')->label('Départements')->badge()->color('gray'),
                IconColumn::make('is_affiliated')->label('Affiliée')->boolean(),
            ])
            ->recordActions([EditAction::make()]);
    }

    public static function getPages(): array
    {
        return ['index' => ListFaculties::route('/'), 'create' => CreateFaculty::route('/create'), 'edit' => EditFaculty::route('/{record}/edit')];
    }
}
