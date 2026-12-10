<x-filament-panels::page>
    <div style="display:flex;gap:1rem;flex-wrap:wrap;align-items:end">
        <label style="display:grid;gap:.3rem;font-size:.85rem">Classe
            <select wire:model.live="classId" class="fi-select-input" style="min-width:14rem;padding:.45rem .6rem;border-radius:.5rem;border:1px solid rgba(127,127,127,.35);background:transparent">
                <option value="">—</option>
                @foreach ($classes as $id => $name)<option value="{{ $id }}">{{ $name }}</option>@endforeach
            </select>
        </label>
        <label style="display:grid;gap:.3rem;font-size:.85rem">ou enseignant
            <select wire:model.live="teacherId" style="min-width:14rem;padding:.45rem .6rem;border-radius:.5rem;border:1px solid rgba(127,127,127,.35);background:transparent">
                <option value="">—</option>
                @foreach ($teachers as $id => $name)<option value="{{ $id }}">{{ $name }}</option>@endforeach
            </select>
        </label>
    </div>
    <x-filament::section>
        <x-week-grid :items="$lessons" :show="$teacherId ? 'class' : 'teacher'" />
    </x-filament::section>
</x-filament-panels::page>
