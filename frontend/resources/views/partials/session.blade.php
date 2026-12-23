<div class="session-box">
    <strong>{{ $nccUser['displayName']??'' }}</strong>
    <small class="muted">{{ ['ADMIN'=>'Administrador','OPERATOR'=>'Operador','VIEWER'=>'Visualizador'][$nccUser['role']??'']??'—' }}</small>
    <form method="POST" action="{{ route('logout') }}">@csrf<button class="button sign-out" type="submit">Sair</button></form>
</div>
