<x-layouts.public title="Créer mon accès — Nanya">
    <h1>Créer mon accès</h1>
    <p>Pour les parents et les étudiants. Utilisez le numéro de téléphone donné à l’école lors de l’inscription.</p>

    @if (! $phone)
        <form class="card" method="post" action="{{ route('family-signup.code') }}">
            @csrf
            <label for="phone">Numéro de téléphone</label>
            <input id="phone" name="phone" type="tel" inputmode="tel" autocomplete="tel" required value="{{ old('phone') }}" placeholder="90 12 34 56">
            @error('phone')<p class="err">{{ $message }}</p>@enderror
            <button type="submit">Recevoir un code par SMS</button>
        </form>
    @else
        <form class="card" method="post" action="{{ route('family-signup.create') }}">
            @csrf
            <p>Si le numéro <b>{{ $phone }}</b> est enregistré à l’école, un code à 6 chiffres vient de lui être envoyé par SMS.</p>
            <p class="muted">Rien reçu après quelques minutes ? Le numéro n’est peut-être pas celui de votre dossier : passez au secrétariat.</p>

            <label for="code">Code reçu</label>
            <input id="code" name="code" inputmode="numeric" autocomplete="one-time-code" maxlength="6" required>
            @error('code')<p class="err">{{ $message }}</p>@enderror

            <label for="password">Choisissez un mot de passe (8 caractères au moins)</label>
            <input id="password" name="password" type="password" autocomplete="new-password" required>
            @error('password')<p class="err">{{ $message }}</p>@enderror

            <label for="password_confirmation">Le même mot de passe, encore une fois</label>
            <input id="password_confirmation" name="password_confirmation" type="password" autocomplete="new-password" required>

            <label for="email">E-mail (facultatif)</label>
            <input id="email" name="email" type="email" autocomplete="email" value="{{ old('email') }}">
            @error('email')<p class="err">{{ $message }}</p>@enderror

            <button type="submit">Créer mon accès</button>
            <p class="muted" style="margin-top:1rem">Ensuite, connectez-vous avec votre numéro de téléphone et ce mot de passe.</p>
        </form>
        <form method="post" action="{{ route('family-signup.code') }}">
            @csrf
            <input type="hidden" name="phone" value="{{ $phone }}">
            <button class="btn line" type="submit">Renvoyer un code</button>
        </form>
    @endif
</x-layouts.public>
