<?php

namespace App\Filament\Resources\Campuses;

use App\Filament\Resources\Campuses\Pages\CreateCampus;
use App\Filament\Resources\Campuses\Pages\EditCampus;
use App\Filament\Resources\Campuses\Pages\ListCampuses;
use App\Models\Campus;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Forms\Components\TextInput;
use Filament\Forms\Components\Toggle;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\IconColumn;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

class CampusResource extends Resource
{
    protected static ?string $model = Campus::class;
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedBuildingOffice2;
    protected static string|\UnitEnum|null $navigationGroup = 'Administration';
    protected static ?int $navigationSort = 1;
    protected static ?string $modelLabel = 'campus';
    protected static ?string $pluralModelLabel = 'Campus';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'name';

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Campus')->columns(2)->schema([
                TextInput::make('name')->label('Nom')->required()->maxLength(120),
                TextInput::make('code')->label('Code court')->maxLength(16),
                TextInput::make('city')->label('Ville'),
                TextInput::make('phone')->label('Téléphone')->tel(),
                TextInput::make('address')->label('Adresse')->columnSpanFull(),
                Toggle::make('is_main')->label('Campus principal'),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->columns([
                TextColumn::make('name')->label('Nom')->searchable()->weight('medium'),
                TextColumn::make('code')->label('Code')->fontFamily('mono'),
                TextColumn::make('city')->label('Ville'),
                TextColumn::make('rooms_count')->counts('rooms')->label('Salles')->alignEnd(),
                TextColumn::make('school_classes_count')->counts('schoolClasses')->label('Classes')->alignEnd(),
                IconColumn::make('is_main')->label('Principal')->boolean(),
            ])
            ->recordActions([EditAction::make()]);
    }

    public static function getPages(): array
    {
        return [
            'index' => ListCampuses::route('/'),
            'create' => CreateCampus::route('/create'),
            'edit' => EditCampus::route('/{record}/edit'),
        ];
    }
}
