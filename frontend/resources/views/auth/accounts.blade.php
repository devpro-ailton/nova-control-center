@extends('auth.layout')
@section('title','Usuários do Control Center')
@section('subtitle','Gerencie somente as contas locais deste painel. Não são contas de clientes da NOVA.')
@section('content')
@php $roles=['ADMIN'=>'Administrador','OPERATOR'=>'Operador','VIEWER'=>'Visualizador']; @endphp
<section class="panel detail account-form">
    <h2>Criar usuário</h2>
    <form method="POST" action="{{ route('accounts.create') }}" class="credentials">
        @csrf
        <div class="form-grid">
            <div><label for="username">Usuário</label><input id="username" name="username" required pattern="[a-zA-Z0-9][a-zA-Z0-9_.\-]{2,31}" maxlength="32" autocomplete="off"></div>
            <div><label for="display_name">Nome de exibição</label><input id="display_name" name="display_name" required maxlength="80"></div>
            <div><label for="role">Perfil</label><select id="role" name="role">@foreach(array_reverse($roles,true) as $key=>$label)<option value="{{ $key }}">{{ $label }}</option>@endforeach</select></div>
        </div>
        <div class="form-grid">
            <div><label for="password">Senha temporária</label><input id="password" name="password" required minlength="12" maxlength="72" type="password" autocomplete="new-password"></div>
            <div><label for="password_confirmation">Confirmar senha</label><input id="password_confirmation" name="password_confirmation" required minlength="12" maxlength="72" type="password" autocomplete="new-password"></div>
        </div>
        <p class="note">A senha temporária será substituída no primeiro acesso.</p>
        <button class="button primary" type="submit">Criar usuário</button>
    </form>
</section>
<section>
    <div class="section-title"><h2>Contas cadastradas</h2><span>{{ count($users) }}</span></div>
    <div class="accounts-grid">
    @foreach($users as $u)
        <article class="panel detail account">
            <div class="section-title"><h3>{{ $u['displayName'] }}</h3><span class="pill {{ $u['active']?'good':'warn' }}">{{ $u['active']?'Ativa':'Desativada' }}</span></div>
            <p class="muted">{{ $u['username'] }} · {{ $roles[$u['role']]??$u['role'] }}</p>
            @if($u['mustChange'])<p class="note">Troca de senha pendente</p>@endif
            @if($u['username']===$nccUser['username'])
                <p class="note">Sua conta. Use Alterar senha para atualizar sua credencial.</p>
            @else
                <form method="POST" action="{{ route('accounts.update',['name'=>$u['username']]) }}" class="credentials compact">
                    @csrf
                    <label>Perfil <select name="role">@foreach($roles as $key=>$label)<option value="{{ $key }}" @selected($u['role']===$key)>{{ $label }}</option>@endforeach</select></label>
                    <label>Estado <select name="active"><option value="1" @selected($u['active'])>Ativa</option><option value="0" @selected(!$u['active'])>Desativada</option></select></label>
                    <button class="button" type="submit">Salvar perfil e estado</button>
                </form>
                <details class="reset-details"><summary>Redefinir senha</summary>
                    <form method="POST" action="{{ route('accounts.reset',['name'=>$u['username']]) }}" class="credentials">
                        @csrf
                        <label>Senha temporária<input type="password" name="password" minlength="12" maxlength="72" required autocomplete="new-password"></label>
                        <label>Confirmar senha<input type="password" name="password_confirmation" minlength="12" maxlength="72" required autocomplete="new-password"></label>
                        <button class="button" type="submit">Redefinir e revogar sessões</button>
                    </form>
                </details>
            @endif
        </article>
    @endforeach
    </div>
</section>
@endsection
