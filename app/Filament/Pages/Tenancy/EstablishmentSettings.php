<?php

namespace App\Filament\Pages\Tenancy;

use App\Support\Permissions\Access;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Forms\Components\Toggle;
use Filament\Pages\Tenancy\EditTenantProfile;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Illuminate\Database\Eloquent\Model;

/** The establishment's own details, and how its report cards look. Direction only. */
class EstablishmentSettings extends EditTenantProfile
{
    public static function getLabel(): string
    {
        return 'Paramètres de l’établissement';
    }

    public static function canView(Model $tenant): bool
    {
        $user = auth()->user();

        return $user && ($user->is_super_admin || $user->hasRole(Access::DIRECTOR));
    }

    public function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Coordonnées')->columns(2)->schema([
                TextInput::make('name')->label('Nom')->required()->maxLength(150),
                TextInput::make('short_name')->label('Nom court')->maxLength(60),
                TextInput::make('city')->label('Ville'),
                TextInput::make('address')->label('Adresse'),
                TextInput::make('phone')->label('Téléphone')->tel(),
                TextInput::make('email')->label('E-mail')->email(),
            ]),
            Section::make('Bulletins')->columns(2)->schema([
                Select::make('report_card_style')->label('Présentation')->required()->options([
                    'coefficients' => 'Moyennes sur 20 avec coefficients et rang',
                    'percentages' => 'Points sur un maximum par cours, en pourcentages',
                ])->helperText('Les deux présentations calculent à partir des mêmes notes. À ajuster sur un modèle officiel du pays.'),
                Toggle::make('show_rank')->label('Afficher le rang de l’élève')->inline(false),
                TextInput::make('ministry_line')->label('En-tête officiel')->columnSpanFull()
                    ->placeholder('République Togolaise — Ministère des Enseignements Primaire et Secondaire')
                    ->helperText('Imprimé en haut de chaque bulletin.'),
            ]),
        ]);
    }
}
