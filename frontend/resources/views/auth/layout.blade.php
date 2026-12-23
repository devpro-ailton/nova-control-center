<!doctype html>
<html lang="pt-BR">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>@yield('title') · NOVA Control Center</title><link rel="stylesheet" href="{{ asset('css/dashboard.css') }}"></head>
<body><div class="shell"><aside class="sidebar">
    <div class="brand"><span class="logo">N</span><div><strong>NOVA</strong><small>Control Center</small></div></div>
    <nav aria-label="Navegação">
        @if(!($nccUser['mustChange']??true))
        <a href="{{ route('dashboard') }}">Visão geral</a><a href="{{ route('history') }}">Histórico e gráficos</a>
        @endif
        @include('partials.auth-links')
    </nav>
    @include('partials.session')
    <div class="sidebar-foot"><span class="dot neutral"></span>Monitoramento protegido<br><small>v5.0 · Projeto UNIBF</small></div>
</aside><main>
    <header class="topbar"><div><p class="eyebrow">CONTROLE DE ACESSO</p><h1>@yield('title')</h1><p class="muted">@yield('subtitle')</p></div></header>
    @include('partials.messages')
    @yield('content')
</main></div></body></html>
