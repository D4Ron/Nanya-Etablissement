<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="color-scheme" content="light">
    <title>@yield('title')</title>
    <style>
        body { margin: 0; min-height: 100vh; display: grid; place-content: center; justify-items: center; gap: .75rem; padding: 2rem; text-align: center; background: #f5f3ee; color: #1f2a37; font: 1.05rem/1.5 "Segoe UI", system-ui, sans-serif; }
        img { height: 3.5rem; } h1 { margin: 0; font-size: 1.5rem; } p { margin: 0; color: #5d6470; } a { color: #8a5f22; font-weight: 600; }
    </style>
</head>
<body>
    <img src="{{ asset('brand/nece-on-light.png') }}" alt="NECE">
    <h1>@yield('message')</h1>
    <p>Erreur @yield('code')</p>
    <a href="{{ url('/') }}">Retour à l’accueil</a>
</body>
</html>
