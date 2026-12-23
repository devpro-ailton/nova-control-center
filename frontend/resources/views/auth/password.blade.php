@extends('auth.layout')
@section('title','Alterar senha')
@section('subtitle','Atualize a credencial da sua conta do Control Center.')
@section('content')
@if($nccUser['mustChange']??false)<div class="banner warn">Antes de acessar os módulos, substitua a senha temporária.</div>@endif
<section class="panel detail account-form">
    <form method="POST" action="{{ route('password.update') }}" class="credentials">
        @csrf
        <label for="current_password">Senha atual</label><input id="current_password" name="current_password" type="password" autocomplete="current-password" required maxlength="72">
        <label for="password">Nova senha</label><input id="password" name="password" type="password" autocomplete="new-password" required minlength="12" maxlength="72">
        <label for="password_confirmation">Confirmar nova senha</label><input id="password_confirmation" name="password_confirmation" type="password" autocomplete="new-password" required minlength="12" maxlength="72">
        <p class="note">Mínimo de 12 caracteres e máximo de 72 bytes. A alteração revoga as sessões desta conta.</p>
        <button class="button primary" type="submit">Alterar senha</button>
    </form>
</section>
@endsection
