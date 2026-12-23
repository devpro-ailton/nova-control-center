@if(!($nccUser['mustChange']??true))
    @if(($nccUser['role']??'')==='ADMIN')
        <a href="{{ route('accounts') }}" @if(request()->routeIs('accounts')) class="selected" @endif>Usuários do Control Center</a>
        <a href="{{ route('nova.clients') }}" @if(request()->routeIs('nova.clients')) class="selected" @endif>Clientes NOVA</a>
        <a href="{{ route('operations') }}" @if(request()->routeIs('operations')) class="selected" @endif>Operações Docker</a>
        <a href="{{ route('governance') }}" @if(request()->routeIs('governance')) class="selected" @endif>Gestão e alertas</a>
    @endif
    @if(in_array($nccUser['role']??'', ['ADMIN','OPERATOR'], true))
        <a href="{{ route('audit') }}" @if(request()->routeIs('audit')) class="selected" @endif>Auditoria</a>
    @endif
@endif
<a href="{{ route('password.form') }}" @if(request()->routeIs('password.form')) class="selected" @endif>Alterar senha</a>
