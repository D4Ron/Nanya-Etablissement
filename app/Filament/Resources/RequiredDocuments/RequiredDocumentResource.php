<?php

namespace App\Filament\Resources\RequiredDocuments;

use App\Filament\Resources\RequiredDocuments\Pages\CreateRequiredDocument;
use App\Filament\Resources\RequiredDocuments\Pages\EditRequiredDocument;
use App\Filament\Resources\RequiredDocuments\Pages\ListRequiredDocuments;
use App\Models\RequiredDocument;
use BackedEnum;
use Filament\Actions\DeleteAction;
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
use Filament\Tables\Table;

/** Documents asked for in application files. */
class RequiredDocumentResource extends Resource
{
    protected static ?string $model = RequiredDocument::class;

    protected static ?string $slug = 'pieces-a-fournir';

    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedPaperClip;

    protected static string|\UnitEnum|null $navigationGroup = 'Administration';

    protected static ?int $navigationSort = 8;

    protected static ?string $modelLabel = 'pièce';

    protected static ?string $pluralModelLabel = 'Pièces à fournir';

    protected static bool $hasTitleCaseModelLabel = false;

    protected static ?string $recordTitleAttribute = 'name';

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make()->columns(2)->columnSpanFull()->schema([
                TextInput::make('name')->label('Pièce')->placeholder('Extrait de naissance')->required(),
                Select::make('cycle_id')->label('Cycle')->relationship('cycle', 'name')->placeholder('Tous les cycles'),
                Toggle::make('is_mandatory')->label('Obligatoire pour inscrire')->default(true),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->columns([
                TextColumn::make('name')->label('Pièce')->weight('medium'),
                TextColumn::make('cycle.name')->label('Cycle')->placeholder('Tous'),
                IconColumn::make('is_mandatory')->label('Obligatoire')->boolean(),
            ])
            ->recordActions([EditAction::make(), DeleteAction::make()]);
    }

    public static function getPages(): array
    {
        return ['index' => ListRequiredDocuments::route('/'), 'create' => CreateRequiredDocument::route('/create'), 'edit' => EditRequiredDocument::route('/{record}/edit')];
    }
}
