<?php

namespace App\Filament\Resources\Rooms;

use App\Enums\RoomType;
use App\Filament\Resources\Rooms\Pages\CreateRoom;
use App\Filament\Resources\Rooms\Pages\EditRoom;
use App\Filament\Resources\Rooms\Pages\ListRooms;
use App\Models\Room;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Forms\Components\Toggle;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\IconColumn;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;

class RoomResource extends Resource
{
    protected static ?string $model = Room::class;
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedHomeModern;
    protected static string|\UnitEnum|null $navigationGroup = 'Administration';
    protected static ?int $navigationSort = 5;
    protected static ?string $modelLabel = 'salle';
    protected static ?string $pluralModelLabel = 'Salles';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'name';

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Salle')->columns(2)->schema([
                Select::make('campus_id')->label('Campus')->relationship('campus', 'name')->required()->preload(),
                TextInput::make('name')->label('Nom')->required(),
                Select::make('type')->label('Type')->options(RoomType::class)->default(RoomType::Classroom)->required(),
                TextInput::make('capacity')->label('Capacité')->numeric()->minValue(1),
                Toggle::make('is_bookable')->label('Réservable')->default(true),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->defaultSort('name')
            ->columns([
                TextColumn::make('name')->label('Salle')->searchable()->weight('medium'),
                TextColumn::make('campus.name')->label('Campus'),
                TextColumn::make('type')->label('Type'),
                TextColumn::make('capacity')->label('Capacité')->alignEnd(),
                IconColumn::make('is_bookable')->label('Réservable')->boolean(),
            ])
            ->filters([
                SelectFilter::make('campus_id')->label('Campus')->relationship('campus', 'name'),
                SelectFilter::make('type')->label('Type')->options(RoomType::class),
            ])
            ->recordActions([EditAction::make()]);
    }

    public static function getPages(): array
    {
        return [
            'index' => ListRooms::route('/'),
            'create' => CreateRoom::route('/create'),
            'edit' => EditRoom::route('/{record}/edit'),
        ];
    }
}
