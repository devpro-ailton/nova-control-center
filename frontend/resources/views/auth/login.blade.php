<!doctype html>
<html lang="pt-BR">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Entrar · NOVA Control Center</title><link rel="stylesheet" href="{{ asset('css/dashboard.css') }}"></head>
<body class="login-screen">
    <main class="login-card panel">
        <div class="brand login-brand"><span class="logo">N</span><div><strong>NOVA</strong><small>Control Center</small></div></div>
        <h1>Entrar</h1><p class="muted">Acesse o monitoramento da infraestrutura NOVA.</p>
        @include('partials.messages')
        <form method="POST" action="{{ route('login.submit') }}" class="credentials">
            @csrf
            <label for="username">Usuário</label><input id="username" name="username" required maxlength="32" autocomplete="username" autofocus>
            <label for="password">Senha</label><input type="password" id="password" name="password" required maxlength="72" autocomplete="current-password">
            <button class="button primary" type="submit">Entrar</button>
        </form>
        <p class="note">Acesso local via túnel SSH.</p>
    </main>
</body>
</html>
