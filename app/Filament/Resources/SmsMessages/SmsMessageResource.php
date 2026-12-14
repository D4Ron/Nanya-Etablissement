<?php

namespace App\Filament\Resources\SmsMessages;

use App\Filament\Resources\SmsMessages\Pages\ListSmsMessages;
use App\Jobs\SendSms;
use App\Models\SmsMessage;
use BackedEnum;
use Filament\Actions\Action;
use Filament\Resources\Resource;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Model;

/** Every text message sent to families, with its delivery status. Read-only, plus "send again". */
class SmsMessageResource extends Resource
{
    protected static ?string $model = SmsMessage::class;
    protected static ?string $slug = 'sms';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedChatBubbleLeftEllipsis;
    protected static string|\UnitEnum|null $navigationGroup = 'Vie scolaire';
    protected static ?int $navigationSort = 90;
    protected static ?string $modelLabel = 'SMS';
    protected static ?string $pluralModelLabel = 'SMS envoyés';
    protected static bool $hasTitleCaseModelLabel = false;

    public const KINDS = [
        'AbsenceRecorded' => 'Absence', 'GradesPublished' => 'Notes publiées', 'PaymentReceived' => 'Paiement reçu',
        'SignupCode' => 'Code d’accès', 'FamilyMessage' => 'Message',
    ];

    public static function canViewAny(): bool
    {
        return auth()->user()?->can('guardians.view') ?? false;
    }

    public static function canCreate(): bool { return false; }
    public static function canEdit(Model $record): bool { return false; }
    public static function canDelete(Model $record): bool { return false; }

    public static function table(Table $table): Table
    {
        return $table
            ->defaultSort('created_at', 'desc')
            ->columns([
                TextColumn::make('created_at')->label('Quand')->dateTime('d/m/Y H:i')->sortable(),
                TextColumn::make('to')->label('Numéro')->fontFamily('mono')->searchable(),
                TextColumn::make('kind')->label('Objet')->formatStateUsing(fn ($state) => self::KINDS[$state] ?? $state),
                TextColumn::make('body')->label('Message')->limit(70)->tooltip(fn (SmsMessage $r) => $r->body)->searchable()->wrap(),
                TextColumn::make('status')->label('Statut')->badge()
                    ->formatStateUsing(fn ($state) => SmsMessage::STATUSES[$state] ?? $state)
                    ->color(fn ($state) => ['sent' => 'success', 'failed' => 'danger'][$state] ?? 'warning')
                    ->description(fn (SmsMessage $r) => $r->status === 'failed' ? $r->error : null),
            ])
            ->filters([
                SelectFilter::make('status')->label('Statut')->options(SmsMessage::STATUSES),
                SelectFilter::make('kind')->label('Objet')->options(self::KINDS),
            ])
            ->recordActions([
                Action::make('retry')->label('Renvoyer')->icon(Heroicon::OutlinedArrowPath)
                    ->visible(fn (SmsMessage $r) => $r->status === 'failed')
                    ->action(function (SmsMessage $r): void {
                        $r->update(['status' => 'queued', 'error' => null]);
                        SendSms::dispatch($r->id);
                    }),
            ]);
    }

    public static function getPages(): array
    {
        return ['index' => ListSmsMessages::route('/')];
    }
}
