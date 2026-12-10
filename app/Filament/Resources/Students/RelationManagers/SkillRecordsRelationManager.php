<?php

namespace App\Filament\Resources\Students\RelationManagers;

use App\Enums\SkillDomain;
use App\Enums\SkillLevel;
use App\Filament\Shared\Options;
use Filament\Actions\CreateAction;
use Filament\Actions\DeleteAction;
use Filament\Actions\EditAction;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Forms\Components\ToggleButtons;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Schemas\Schema;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Model;

/** D6: preschool skills follow-up (shown only for preschool children). */
class SkillRecordsRelationManager extends RelationManager
{
    protected static string $relationship = 'skillRecords';
    protected static ?string $title = 'Suivi des compétences';
    protected static ?string $modelLabel = 'observation';

    public static function canViewForRecord(Model $ownerRecord, string $pageClass): bool
    {
        $enrolment = $ownerRecord->currentEnrolment()->with('schoolClass.level.cycle')->first();

        return $enrolment?->schoolClass?->level?->cycle?->type === \App\Enums\CycleType::Preschool && parent::canViewForRecord($ownerRecord, $pageClass);
    }

    public function form(Schema $schema): Schema
    {
        return $schema->columns(2)->components([
            Select::make('academic_period_id')->label('Période')->options(fn () => Options::currentPeriods())->default(fn () => Options::currentPeriodId())->required(),
            Select::make('domain')->label('Domaine')->options(SkillDomain::class)->required(),
            TextInput::make('skill')->label('Compétence observée')->required()->columnSpanFull()->placeholder('Reconnaît les couleurs primaires'),
            ToggleButtons::make('level')->label('Niveau')->options(SkillLevel::class)->inline()->required()->columnSpanFull(),
            TextInput::make('comment')->label('Commentaire')->columnSpanFull(),
        ]);
    }

    public function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn ($query) => $query->with('period'))
            ->columns([
                TextColumn::make('period.name')->label('Période'),
                TextColumn::make('domain')->label('Domaine'),
                TextColumn::make('skill')->label('Compétence')->wrap(),
                TextColumn::make('level')->label('Niveau')->badge(),
                TextColumn::make('comment')->label('Commentaire')->placeholder('—')->toggleable(),
            ])
            ->headerActions([CreateAction::make()->label('Ajouter une observation')])
            ->recordActions([EditAction::make(), DeleteAction::make()]);
    }
}
