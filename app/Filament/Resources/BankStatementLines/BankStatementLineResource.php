<?php

namespace App\Filament\Resources\BankStatementLines;

use App\Filament\Resources\BankStatementLines\Pages\ListBankStatementLines;
use App\Models\BankStatementLine;
use App\Models\Invoice;
use App\Services\Billing\BankReconciliation;
use BackedEnum;
use Filament\Actions\Action;
use Filament\Facades\Filament;
use Filament\Forms\Components\Select;
use Filament\Notifications\Notification;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\Filter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Validation\ValidationException;

/** Deposits reported by the bank, imported from its statement. */
class BankStatementLineResource extends Resource
{
    protected static ?string $model = BankStatementLine::class;

    protected static ?string $slug = 'releves';

    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedBanknotes;

    protected static string|\UnitEnum|null $navigationGroup = 'Finances';

    protected static ?int $navigationSort = 4;

    protected static ?string $modelLabel = 'versement';

    protected static ?string $pluralModelLabel = 'Relevés bancaires';

    protected static bool $hasTitleCaseModelLabel = false;

    protected static ?string $recordTitleAttribute = 'reference';

    public static function canCreate(): bool
    {
        return false;
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make()->columns(2)->columnSpanFull()->schema([

            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->columns([
                TextColumn::make('booked_on')->label('Date')->date('d/m/Y')->sortable(),
                TextColumn::make('bank')->label('Banque'),
                TextColumn::make('reference')->label('Référence')->fontFamily('mono')->searchable()->placeholder('—'),
                TextColumn::make('description')->label('Libellé')->searchable()->wrap()->placeholder('—'),
                TextColumn::make('amount')->label('Montant')->alignEnd()->formatStateUsing(fn ($state) => Filament::getTenant()->country->formatMoney((float) $state)),
                TextColumn::make('payment.invoice.student.full_name')->label('Affecté à')->placeholder('Non affecté'),
            ])
            ->modifyQueryUsing(fn (Builder $query) => $query->with('payment.invoice.student'))
            ->defaultSort('booked_on', 'desc')
            ->filters([
                Filter::make('free')->label('Non affectés')->query(fn (Builder $query) => $query->whereNull('payment_id')),
            ])
            ->recordActions([
                Action::make('assign')->label('Affecter')->icon(Heroicon::OutlinedUserPlus)
                    ->visible(fn (BankStatementLine $record) => $record->payment_id === null)
                    ->authorize('update')
                    ->modalDescription('Pour un versement arrivé sans bordereau : choisissez l’étudiant concerné.')
                    ->schema(fn (BankStatementLine $record) => [
                        Select::make('invoice_id')->label('Étudiant')->required()->searchable()
                            ->options(fn () => Invoice::with('student')->whereRaw('total - paid >= CAST(? AS NUMERIC)', [$record->amount])->get()
                                ->mapWithKeys(fn (Invoice $i) => [$i->id => "{$i->student->full_name} — {$i->student->matricule}"])),
                    ])
                    ->action(function (BankStatementLine $record, array $data, BankReconciliation $bank): void {
                        try {
                            $payment = $bank->assign($record, Invoice::findOrFail($data['invoice_id']));
                            Notification::make()->title("Reçu {$payment->receipt_number} créé")->success()->send();
                        } catch (ValidationException $e) {
                            Notification::make()->title($e->getMessage())->danger()->send();
                        }
                    }),
            ]);
    }

    public static function getPages(): array
    {
        return ['index' => ListBankStatementLines::route('/')];
    }
}
