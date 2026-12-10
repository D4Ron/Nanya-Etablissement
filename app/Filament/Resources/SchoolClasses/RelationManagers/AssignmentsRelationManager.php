<?php

namespace App\Filament\Resources\SchoolClasses\RelationManagers;

use App\Models\StaffProfile;
use App\Models\Subject;
use Filament\Actions\CreateAction;
use Filament\Actions\DeleteAction;
use Filament\Actions\EditAction;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Schemas\Components\Utilities\Get;
use Filament\Schemas\Schema;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

/** Who teaches what in this class. */
class AssignmentsRelationManager extends RelationManager
{
    protected static string $relationship = 'assignments';
    protected static ?string $title = 'Enseignements';
    protected static ?string $modelLabel = 'enseignement';

    public function form(Schema $schema): Schema
    {
        return $schema->columns(2)->components([
            Select::make('subject_id')->label('Matière')->options(fn () => Subject::orderBy('name')->pluck('name', 'id'))->required()->live()
                ->unique(ignoreRecord: true, modifyRuleUsing: fn ($rule) => $rule->where('school_class_id', $this->getOwnerRecord()->getKey())),
            Select::make('staff_profile_id')->label('Enseignant')
                ->options(fn (Get $get) => StaffProfile::with('user')
                    ->when($get('subject_id'), fn ($query, $subject) => $query->whereHas('subjects', fn ($s) => $s->whereKey($subject)))
                    ->get()->sortBy('name')->pluck('name', 'id'))
                ->helperText('Seuls les enseignants de cette matière sont proposés.'),
            TextInput::make('weekly_hours')->label('Heures par semaine')->numeric()->minValue(0.5)->maxValue(20)->step(0.5),
        ]);
    }

    public function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn ($query) => $query->with(['subject', 'teacher.user'])->withCount('slots'))
            ->columns([
                TextColumn::make('subject.name')->label('Matière')->weight('medium'),
                TextColumn::make('teacher.user.name')->label('Enseignant')->placeholder('À pourvoir'),
                TextColumn::make('weekly_hours')->label('h / sem.')->alignEnd()->placeholder('—'),
                TextColumn::make('slots_count')->label('Créneaux')->alignEnd(),
            ])
            ->headerActions([CreateAction::make()->label('Ajouter')])
            ->recordActions([EditAction::make(), DeleteAction::make()]);
    }
}
