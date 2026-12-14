<?php

namespace App\Services\Import;

use OpenSpout\Reader\CSV\Options as CsvOptions;
use OpenSpout\Reader\CSV\Reader as CsvReader;
use OpenSpout\Reader\XLSX\Reader as XlsxReader;
use OpenSpout\Writer\XLSX\Writer as XlsxWriter;
use OpenSpout\Common\Entity\Row;
use OpenSpout\Common\Entity\Style\Style;

/**
 * Reads the first sheet of an Excel (.xlsx) or CSV file into rows keyed by
 * a normalised header ("Né(e) le" → "nee le"), and writes templates.
 */
final class Spreadsheet
{
    public const MAX_ROWS = 5000;

    /** @return list<array{line: int, values: array<string, string>}> */
    public static function read(string $path, ?string $originalName = null): array
    {
        $extension = strtolower(pathinfo($originalName ?? $path, PATHINFO_EXTENSION));

        if ($extension === 'csv' || $extension === 'txt') {
            $options = new CsvOptions();
            $options->FIELD_DELIMITER = self::guessDelimiter($path);
            $reader = new CsvReader($options);
        } elseif ($extension === 'xlsx') {
            $reader = new XlsxReader();
        } else {
            throw new ImportException('Format non pris en charge : envoyez un fichier Excel (.xlsx) ou CSV.');
        }

        $reader->open($path);
        $rows = [];
        $headers = null;

        try {
            foreach ($reader->getSheetIterator() as $sheet) {
                $line = 0;
                foreach ($sheet->getRowIterator() as $row) {
                    $line++;
                    $cells = array_map(fn ($v) => self::cell($v), $row->toArray());

                    if ($headers === null) {
                        if (array_filter($cells, fn ($c) => $c !== '') === []) {
                            continue;
                        }
                        $headers = array_map(fn ($h) => self::key($h), $cells);

                        continue;
                    }

                    if (array_filter($cells, fn ($c) => $c !== '') === []) {
                        continue;
                    }

                    $values = [];
                    foreach ($headers as $i => $h) {
                        if ($h !== '') {
                            $values[$h] = $cells[$i] ?? '';
                        }
                    }
                    $rows[] = ['line' => $line, 'values' => $values];

                    if (count($rows) > self::MAX_ROWS) {
                        throw new ImportException('Fichier trop long : '.self::MAX_ROWS.' lignes au plus par import.');
                    }
                }
                break; // first sheet only
            }
        } finally {
            $reader->close();
        }

        if ($headers === null) {
            throw new ImportException('Le fichier est vide.');
        }

        return $rows;
    }

    /** Header text to a comparable key: lowercase, no accents, no punctuation. */
    public static function key(string $header): string
    {
        $h = \Illuminate\Support\Str::ascii(mb_strtolower(trim($header)));
        $h = preg_replace('/[^a-z0-9]+/', ' ', $h);

        return trim($h);
    }

    /** Writes a one-sheet .xlsx with bold headers and example rows; returns the file path. */
    public static function template(array $headers, array $examples): string
    {
        $path = tempnam(sys_get_temp_dir(), 'tpl').'.xlsx';
        $writer = new XlsxWriter();
        $writer->openToFile($path);
        $writer->addRow(Row::fromValues($headers, (new Style())->withFontBold(true)));
        foreach ($examples as $example) {
            $writer->addRow(Row::fromValues($example));
        }
        $writer->close();

        return $path;
    }

    private static function cell(mixed $value): string
    {
        if ($value instanceof \DateTimeInterface) {
            return $value->format('Y-m-d');
        }

        if (is_float($value) && floor($value) === $value) {
            return (string) (int) $value;
        }

        return trim((string) $value);
    }

    private static function guessDelimiter(string $path): string
    {
        $first = (string) fgets(fopen($path, 'r'));
        $counts = [';' => substr_count($first, ';'), ',' => substr_count($first, ','), "\t" => substr_count($first, "\t")];
        arsort($counts);

        return array_key_first($counts);
    }
}
