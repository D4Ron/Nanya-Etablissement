<?php

namespace App\Filament\Resources\YearDecisions\Pages;

use App\Filament\Resources\YearDecisions\YearDecisionResource;
use Filament\Actions\CreateAction;
use Filament\Resources\Pages\ListRecords;

class ListYearDecisions extends ListRecords
{
    protected static string $resource = YearDecisionResource::class;

    protected function getHeaderActions(): array
    {
        return [];
    }
}
