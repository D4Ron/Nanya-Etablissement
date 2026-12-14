<?php

namespace App\Filament\Shared;

use App\Models\AcademicPeriod;
use App\Models\Payment;
use App\Models\Student;
use App\Services\Documents\PdfDocuments;
use App\Services\Portal\StudentOverview;
use App\Support\Tenancy\TenantContext;
use Filament\Actions\Action;
use Filament\Forms\Components\Select;
use Filament\Pages\Page;
use Filament\Panel;
use Filament\Support\Icons\Heroicon;
use Illuminate\Support\Collection;
use Symfony\Component\HttpFoundation\StreamedResponse;

/**
 * Home page of the parent and student spaces. The child shown is always
 * resolved again from the signed-in user's own links, never trusted from
 * the browser.
 */
abstract class FamilyHome extends Page
{
    protected string $view = 'portal.family-home';
    protected static string|\BackedEnum|null $navigationIcon = Heroicon::OutlinedHome;

    public ?int $childId = null;

    /** Children this user may see. */
    abstract protected function children(): Collection;

    abstract public function audience(): string;

    public static function getRoutePath(Panel $panel): string
    {
        return '/';
    }

    public function mount(): void
    {
        $this->childId = $this->children()->first()?->id;
    }

    public function child(): ?Student
    {
        $children = $this->children();

        return $children->firstWhere('id', $this->childId) ?? $children->first();
    }

    public function selectChild(int $id): void
    {
        $this->childId = $id;
    }

    protected function getViewData(): array
    {
        $child = $this->child();

        return [
            'children' => $this->children(),
            'data' => $child ? app(StudentOverview::class)->for($child) : null,
            'audience' => $this->audience(),
        ];
    }

    /** The child's current invoice, when the family can pay it online. */
    private function payableInvoice(): ?\App\Models\Invoice
    {
        $child = $this->child();
        if ($this->audience() !== 'parent' || ! $child?->currentEnrolment) {
            return null;
        }

        $invoice = app(TenantContext::class)->run($child->establishment, fn () => $child->currentEnrolment->invoice()->with('establishment.country', 'student')->first());

        return $invoice && app(\App\Services\Billing\OnlinePayments::class)->availableFor($invoice) ? $invoice : null;
    }

    protected function getHeaderActions(): array
    {
        return [
            Action::make('payOnline')->label('Payer en ligne')->icon(Heroicon::OutlinedDevicePhoneMobile)
                ->visible(fn () => $this->payableInvoice() !== null)
                ->modalHeading(fn () => 'Payer la scolarité de '.$this->child()->first_name)
                ->modalDescription('Vous serez dirigé vers la page sécurisée de paiement (T-Money, Moov Money). Le reçu arrive par SMS dès que le paiement est confirmé.')
                ->fillForm(fn () => ['amount' => $this->payableInvoice()->balance, 'phone' => auth()->user()->phone])
                ->schema(fn () => [
                    \Filament\Forms\Components\TextInput::make('amount')->label('Montant')->numeric()->required()
                        ->minValue(100)->maxValue($this->payableInvoice()?->balance)
                        ->suffix($this->payableInvoice()?->establishment->country->currency_symbol),
                    \Filament\Forms\Components\TextInput::make('phone')->label('Numéro Mobile Money')->tel(),
                ])
                ->modalSubmitActionLabel('Continuer vers le paiement')
                ->action(function (array $data) {
                    $invoice = $this->payableInvoice();
                    abort_unless($invoice, 403);

                    try {
                        $url = app(\App\Services\Billing\OnlinePayments::class)->start($invoice, auth()->user(), (float) $data['amount'], $data['phone'] ?? null);
                    } catch (\Illuminate\Validation\ValidationException $e) {
                        throw $e;
                    } catch (\Throwable $e) {
                        report($e);
                        \Filament\Notifications\Notification::make()->danger()->title('Paiement en ligne indisponible pour le moment')->body('Réessayez plus tard ou payez à la caisse.')->send();

                        return null;
                    }

                    return $this->redirect($url);
                }),

            Action::make('reportCard')->label('Bulletin (PDF)')->icon(Heroicon::OutlinedDocumentArrowDown)->color('gray')
                ->visible(fn () => $this->child()?->currentEnrolment !== null)
                ->schema(fn () => [Select::make('period')->label('Période')->required()
                    ->options(fn () => app(TenantContext::class)->run($this->child()->establishment,
                        fn () => AcademicPeriod::where('academic_year_id', $this->child()->currentEnrolment->academic_year_id)->orderBy('position')->pluck('name', 'id')))])
                ->modalSubmitActionLabel('Télécharger')
                ->action(function (array $data, PdfDocuments $pdf) {
                    $child = $this->child();

                    return app(TenantContext::class)->run($child->establishment, function () use ($child, $data, $pdf) {
                        $period = AcademicPeriod::findOrFail($data['period']);

                        return $pdf->download($pdf->reportCards($child->currentEnrolment->schoolClass, $period, $child, publishedOnly: true),
                            "bulletin-{$child->matricule}-{$period->name}.pdf");
                    });
                }),
        ];
    }

    public function downloadReceipt(int $paymentId): StreamedResponse
    {
        $child = $this->child();

        return app(TenantContext::class)->run($child->establishment, function () use ($child, $paymentId) {
            $payment = Payment::whereKey($paymentId)->whereHas('invoice', fn ($query) => $query->where('student_id', $child->id))->firstOrFail();
            $pdf = app(PdfDocuments::class);

            return $pdf->download($pdf->receipt($payment), "recu-{$payment->receipt_number}.pdf");
        });
    }
}
