<?php

namespace App\Filament\Pages;

use App\Models\Student;
use App\Models\User;
use App\Services\Import\ImportException;
use App\Services\Import\Spreadsheet;
use App\Services\Import\StaffImporter;
use App\Services\Import\StudentImporter;
use BackedEnum;
use Filament\Facades\Filament;
use Filament\Notifications\Notification;
use Filament\Pages\Page;
use Filament\Support\Icons\Heroicon;
use Livewire\WithFileUploads;
use OpenSpout\Common\Entity\Row;
use OpenSpout\Writer\XLSX\Writer;
use Symfony\Component\HttpFoundation\BinaryFileResponse;

/**
 * Bringing the existing lists in: pupils (with parents and classes) or staff,
 * from Excel or CSV. The file is checked line by line first; nothing is
 * written until the office confirms, and lines with errors are left out.
 */
class ImportData extends Page
{
    use WithFileUploads;

    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedArrowUpTray;
    protected static string|\UnitEnum|null $navigationGroup = 'Administration';
    protected static ?int $navigationSort = 5;
    protected static ?string $navigationLabel = 'Importer des listes';
    protected static ?string $title = 'Importer des listes';
    protected static ?string $slug = 'import';
    protected string $view = 'filament.pages.import-data';

    public string $kind = 'students';
    public $file = null;
    public ?array $report = null;
    /** Cache key of the parsed rows, kept between "check" and "import" so the same lines are written. */
    public ?string $token = null;
    public ?array $done = null;

    public static function canAccess(): bool
    {
        $user = auth()->user();

        return $user && ($user->can('create', Student::class) || $user->can('create', User::class));
    }

    public function canImport(string $kind): bool
    {
        return $kind === 'students' ? auth()->user()->can('create', Student::class) : auth()->user()->can('create', User::class);
    }

    public function updatedKind(): void
    {
        $this->reset(['file', 'report', 'token', 'done']);
    }

    public function updatedFile(): void
    {
        $this->reset(['report', 'token', 'done']);
        $this->resetErrorBag();
        $this->validate(['file' => 'file|max:10240|mimes:xlsx,csv,txt']);

        abort_unless($this->canImport($this->kind), 403);

        try {
            $rows = Spreadsheet::read($this->file->getRealPath(), $this->file->getClientOriginalName());
        } catch (ImportException $e) {
            $this->addError('file', $e->getMessage());

            return;
        } catch (\Throwable) {
            $this->addError('file', 'Fichier illisible. Enregistrez-le en .xlsx ou en CSV puis réessayez.');

            return;
        }

        $this->token = 'import:'.auth()->id().':'.\Illuminate\Support\Str::uuid();
        cache()->put($this->token, ['kind' => $this->kind, 'tenant' => Filament::getTenant()->getKey(), 'rows' => $rows], now()->addHour());
        $this->report = $this->importer()->check($rows);
    }

    private function rows(): ?array
    {
        $stored = $this->token && str_starts_with($this->token, 'import:'.auth()->id().':') ? cache()->get($this->token) : null;

        return $stored && $stored['kind'] === $this->kind && $stored['tenant'] === Filament::getTenant()->getKey() ? $stored['rows'] : null;
    }

    public function import(): void
    {
        $rows = $this->rows();
        abort_unless($rows && $this->canImport($this->kind), 403);

        $result = $this->importer()->import($rows);
        cache()->forget($this->token);
        $this->token = null;
        $this->done = $result;
        $this->report = null;
        $this->file = null;

        if ($this->kind === 'students') {
            Notification::make()->success()->title("{$result['students']} élève(s) importé(s)")
                ->body("{$result['guardians_created']} responsable(s) créé(s), {$result['guardians_reused']} déjà connu(s) (frères et sœurs).")->send();
        } else {
            Notification::make()->success()->title(($result['created'] + $result['linked']).' membre(s) du personnel ajouté(s)')->send();
        }
    }

    /** New staff accounts and their temporary passwords, downloaded once. */
    public function downloadCredentials(): ?BinaryFileResponse
    {
        $credentials = $this->done['credentials'] ?? [];
        if ($credentials === []) {
            return null;
        }

        $path = tempnam(sys_get_temp_dir(), 'acc').'.xlsx';
        $writer = new Writer();
        $writer->openToFile($path);
        $writer->addRow(Row::fromValues(['Nom', 'Identifiant (e-mail)', 'Mot de passe provisoire', 'Adresse']));
        foreach ($credentials as $c) {
            $writer->addRow(Row::fromValues([$c['name'], $c['email'], $c['password'], url('/admin')]));
        }
        $writer->close();

        // Shown once: the passwords are not kept anywhere else.
        $this->done['credentials'] = [];

        return response()->download($path, 'acces-personnel.xlsx')->deleteFileAfterSend();
    }

    public function downloadTemplate(): BinaryFileResponse
    {
        $path = $this->kind === 'students' ? StudentImporter::templatePath() : StaffImporter::templatePath();

        return response()->download($path, $this->kind === 'students' ? 'modele-eleves.xlsx' : 'modele-personnel.xlsx')->deleteFileAfterSend();
    }

    private function importer(): StudentImporter|StaffImporter
    {
        $establishment = Filament::getTenant();

        return $this->kind === 'students' ? new StudentImporter($establishment) : new StaffImporter($establishment);
    }
}
