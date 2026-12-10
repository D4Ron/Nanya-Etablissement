<!doctype html>
<html lang="fr">
<head>
<meta charset="utf-8">
<style>
    @page { margin: 26px 34px; }
    * { font-family: "DejaVu Sans", sans-serif; }
    body { font-size: 10.5px; color: #1f2b37; }
    .head { width: 100%; border-bottom: 1.4px solid #1f2b37; padding-bottom: 8px; margin-bottom: 14px; }
    .head td { vertical-align: middle; }
    .head .logo { width: 54px; }
    .head h1 { font-size: 15px; margin: 0; }
    .head small { color: #5d6873; display: block; }
    .doc { text-align: right; }
    .doc b { font-size: 14px; display: block; }
    table.grid { width: 100%; border-collapse: collapse; }
    table.grid th { background: #f0ede6; text-align: left; font-size: 9.5px; text-transform: uppercase; letter-spacing: .4px; padding: 5px 6px; border: 1px solid #d8d3c8; }
    table.grid td { padding: 5px 6px; border: 1px solid #e2ddd2; }
    .num { text-align: right; font-family: "DejaVu Sans Mono", monospace; }
    .muted { color: #78828c; }
    .box { border: 1px solid #d8d3c8; padding: 8px 10px; margin-top: 10px; }
    .big { font-size: 18px; font-weight: bold; }
    .sign { width: 100%; margin-top: 26px; }
    .sign td { width: 50%; vertical-align: top; height: 70px; }
    .page-break { page-break-after: always; }
    .foot { position: fixed; bottom: -10px; left: 0; right: 0; font-size: 8.5px; color: #a9b0b7; text-align: center; }
</style>
</head>
<body>
<div class="foot">{{ $establishment->name }} — {{ $establishment->address ?: $establishment->city }} — document généré le {{ now()->format('d/m/Y à H:i') }}</div>
@yield('content')
</body>
</html>
