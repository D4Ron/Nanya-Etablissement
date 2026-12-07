<?php

namespace App\Filament\Resources\Students\RelationManagers;

use App\Models\AuthorizedPickup;
use Filament\Actions\Action;
use Filament\Actions\CreateAction;
use Filament\Actions\DeleteAction;
use Filament\Actions\EditAction;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

/** People other than guardians allowed to collect the child, after an ID check. */
class AuthorizedPickupsRelationManager extends RelationManager
{
    protected static string $relationship = 'authorizedPickups';
    protected static ?string $title = 'Personnes autorisées';
    protected static ?string $modelLabel = 'personne autorisée';
    protected static ?string $pluralModelLabel = 'personnes autorisées';

    public function form(Schema $schema): Schema
    {
        return $schema->columns(2)->components([
            TextInput::make('full_name')->label('Nom complet')->required(),
            TextInput::make('relationship')->label('Lien')->placeholder('Chauffeur, voisine…')->required(),
            TextInput::make('phone')->label('Téléphone')->tel(),
            DatePicker::make('valid_until')->label('Valable jusqu’au')->displayFormat('d/m/Y'),
            Select::make('id_document_type')->label('Pièce d’identité')->options([
                'cni' => 'Carte d’identité',
                'passport' => 'Passeport',
                'license' => 'Permis de conduire',
                'other' => 'Autre',
            ]),
            TextInput::make('id_document_number')->label('Numéro de la pièce'),
        ]);
    }

    public function table(Table $table): Table
    {
        return $table
            ->columns([
                TextColumn::make('full_name')->label('Nom')->weight('medium'),
                TextColumn::make('relationship')->label('Lien'),
                TextColumn::make('phone')->label('Téléphone')->fontFamily('mono'),
                TextColumn::make('verified_at')->label('Pièce vérifiée')->dateTime('d/m/Y')->placeholder('Non vérifiée'),
                TextColumn::make('valid_until')->label('Validité')->date('d/m/Y')->placeholder('Sans limite'),
            ])
            ->headerActions([CreateAction::make()->label('Ajouter')])
            ->recordActions([
                Action::make('verify')->label('Vérifier')->icon(Heroicon::OutlinedShieldCheck)
                    ->requiresConfirmation()
                    ->modalDescription('Confirmez avoir vu la pièce d’identité originale.')
                    ->visible(fn (AuthorizedPickup $record) => $record->verified_at === null)
                    ->authorize('update')
                    ->action(fn (AuthorizedPickup $record) => $record->update([
                        'verified_at' => now(),
                        'verified_by' => auth()->id(),
                    ])),
                EditAction::make(),
                DeleteAction::make(),
            ]);
    }
}
