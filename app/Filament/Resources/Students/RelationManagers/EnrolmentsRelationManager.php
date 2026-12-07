<?php

namespace App\Filament\Resources\Students\RelationManagers;

use App\Enums\EnrolmentStatus;
use App\Enums\EnrolmentType;
use App\Filament\Resources\Students\Support\ClassOptions;
use App\Models\Enrolment;
use Filament\Actions\CreateAction;
use Filament\Actions\EditAction;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\Textarea;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Schemas\Schema;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

/** Inscriptions and réinscriptions, one per academic year. */
class EnrolmentsRelationManager extends RelationManager
{
    protected static string $relationship = 'enrolments';
    protected static ?string $title = 'Inscriptions';
    protected static ?string $modelLabel = 'inscription';
    protected static ?string $pluralModelLabel = 'inscriptions';

    public function form(Schema $schema): Schema
    {
        return $schema->columns(2)->components([
            Select::make('school_class_id')->label('Classe')
                ->options(fn () => ClassOptions::all())
                ->searchable()
                ->required()
                ->rules([fn (?Enrolment $record) => ClassOptions::rule($this->getOwnerRecord()->getKey(), $record)])
                ->columnSpanFull(),
            Select::make('type')->label('Type')->options(EnrolmentType::class)
                ->helperText('Laisser vide : déduit de l’historique de l’apprenant.'),
            Select::make('status')->label('Statut')->options(EnrolmentStatus::class)->default(EnrolmentStatus::Active)->required(),
            DatePicker::make('enrolled_on')->label('Date')->default(now())->displayFormat('d/m/Y'),
            Textarea::make('notes')->label('Notes')->rows(2)->columnSpanFull(),
        ]);
    }

    public function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn ($query) => $query->with(['academicYear', 'schoolClass']))
            ->columns([
                TextColumn::make('academicYear.name')->label('Année'),
                TextColumn::make('schoolClass.name')->label('Classe')->weight('medium'),
                TextColumn::make('type')->label('Type'),
                TextColumn::make('status')->label('Statut')->badge()
                    ->color(fn (EnrolmentStatus $state) => $state === EnrolmentStatus::Active ? 'success' : 'gray'),
                TextColumn::make('enrolled_on')->label('Date')->date('d/m/Y'),
            ])
            ->headerActions([CreateAction::make()->label('Inscrire')])
            ->recordActions([EditAction::make()]);
    }
}
