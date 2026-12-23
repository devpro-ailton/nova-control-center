@extends('auth.layout')
@section('title','Clientes NOVA')
@section('subtitle','Assinaturas, configuração dos planos e utilização registrada no banco da NOVA.')
@section('content')
@php
    $state=$data['sourceState']??'UNAVAILABLE';
    $fmt=fn($v)=>$v===null?'—':number_format($v,0,',','.');
    $flag=fn($v)=>$v===null?'—':($v?'Sim':'Não');
    $text=fn($v)=>($v===null||$v==='')?'—':$v;
@endphp
<div class="section-title"><h2>Dados administrativos</h2><a class="button" href="{{ route('nova.clients',['q'=>$query]) }}">Atualizar</a></div>
@if(!$snapshot)
    <article class="panel detail"><span class="pill warn">Coleta indisponível</span><p>Não foi possível obter uma amostra válida. O monitoramento do servidor continua independente.</p></article>
@else
    @php $s=$snapshot['summary']; @endphp
    <article class="panel detail">
        <span class="pill {{ $state==='LIVE'?'good':'warn' }}">{{ $state==='LIVE'?'Dados reais':'Amostra desatualizada' }}</span>
        <p class="note">Última coleta: {{ \Carbon\Carbon::parse($snapshot['collectedAt'])->setTimezone('America/Porto_Velho')->format('d/m/Y H:i:s') }} · {{ $fmt($data['ageSeconds']) }} s atrás.
        Dia local: {{ $snapshot['localDay'] }} · Mês a partir de {{ $snapshot['monthStart'] }}.</p>
        @if($state!=='LIVE')<p>Os dados abaixo são a última leitura disponível, não a situação atual.</p>@endif
    </article>
    <div class="nova-stats">
        @foreach(['userCount'=>'Clientes cadastrados','activePlanCount'=>'Planos ativos','todayRequests'=>'Requisições hoje','betaAcceptedToday'=>'Registros beta hoje','monthRequests'=>'Requisições no mês','monthRecords'=>'Registros de uso no mês','inputTokens'=>'Tokens de entrada registrados','outputTokens'=>'Tokens de saída registrados'] as $key=>$label)
            <article class="panel detail"><p class="muted">{{ $label }}</p><h2>{{ $fmt($s[$key]) }}</h2></article>
        @endforeach
    </div>
    <p class="note">{{ $fmt($s['monthSuccessRecords']) }} registros de sucesso entre {{ $fmt($s['monthRecords']) }} registros mensais. {{ $fmt($s['completeTokenRecords']) }} registros contêm ambos os contadores de tokens não negativos. As somas podem ser incompletas. Requisições são IDs distintos registrados; não são saldo de autorização nem cobrança.</p>
    <div class="section-title"><h2>Clientes e assinaturas</h2><span>{{ count($users) }} exibidos / {{ $fmt($s['userCount']) }} no cadastro</span></div>
    <div class="panel detail">
        <form method="GET" action="{{ route('nova.clients') }}" class="nova-filter credentials">
            <label>Buscar nos até 500 clientes mais recentes<input type="search" name="q" maxlength="100" value="{{ $query }}" placeholder="Nome, referência, plano ou estado"></label>
            <button class="button" type="submit">Buscar</button>
        </form>
        <div class="nova-scroll">
            <table class="nova-table">
                <thead><tr><th>Cliente / referência</th><th>Estado</th><th>Plano / assinatura vigente por datas</th><th>Beta hoje / limite diário</th><th>Requisições hoje / mês</th><th>Tokens entrada / saída · mês</th><th>Limite mensal configurado</th></tr></thead>
                <tbody>
                @forelse($users as $u)
                    <tr>
                    <td><strong>{{ $text($u['displayName']) }}</strong><br><small>{{ $u['reference'] }}</small></td>
                    <td>{{ $text($u['status']) }}</td>
                    <td>{{ $text($u['planCode']) }}<br><small>{{ $text($u['subscriptionStatus']) }} · plano ativo: {{ $flag($u['planActive']) }}</small></td>
                    <td>{{ $fmt($u['betaAcceptedToday']) }} / {{ $fmt($u['dailyLimit']) }}</td>
                    <td>{{ $fmt($u['todayRequests']) }} / {{ $fmt($u['monthRequests']) }}</td>
                    <td>{{ $fmt($u['inputTokens']) }} / {{ $fmt($u['outputTokens']) }}</td>
                    <td>{{ $fmt($u['monthlyLimit']) }}</td>
                    </tr>
                @empty
                    <tr><td colspan="7">Nenhum cliente encontrado nesta amostra.</td></tr>
                @endforelse
                </tbody>
            </table>
        </div>
        <p class="note">Mostra a assinatura mais recente dentro do intervalo de vigência por datas, sem inferir autorização. Estado exibido conforme o banco. Referências abreviadas não são identificadores únicos. Limites representam valores configurados, sem cálculo de cota restante.</p>
    </div>
    <div class="section-title"><h2>Planos e permissões</h2><span>{{ count($snapshot['plans']) }} / {{ $fmt($s['planCount']) }}</span></div>
    <div class="accounts-grid">
    @forelse($snapshot['plans'] as $p)
        <article class="panel detail">
            <div class="section-title"><h3>{{ $text($p['name']) }}</h3><span class="pill {{ $p['active']?'good':'warn' }}">Ativo: {{ $flag($p['active']) }}</span></div>
            <p class="muted">{{ $text($p['code']) }}</p>
            <p>Preço mensal: {{ $text($p['currency']) }} {{ $p['price']===null?'—':number_format($p['price'],2,',','.') }}</p>
            <p>Mensagens/dia: {{ $fmt($p['dailyLimit']) }} · Tokens/mês: {{ $fmt($p['monthlyLimit']) }}<br>Armazenamento: {{ $fmt($p['storageMb']) }} MB</p>
            <details><summary>Permissões configuradas ({{ count($p['permissions']) }}/{{ $p['permissionCount'] }})</summary>
            <ul class="nova-permissions">@foreach($p['permissions'] as $perm)<li>{{ $text($perm['code']) }} <span class="pill {{ $perm['allowed']?'good':'warn' }}">{{ $flag($perm['allowed']) }}</span></li>@endforeach</ul></details>
        </article>
    @empty
        <p>Nenhum plano cadastrado nesta amostra.</p>
    @endforelse
    </div>
    <div class="section-title"><h2>Utilização mensal</h2><span>Até 20 grupos por dimensão</span></div>
    <div class="accounts-grid">
    @foreach(['channels'=>'Canais','models'=>'Modelos de IA'] as $key=>$label)
        <article class="panel detail"><h3>{{ $label }}</h3><div class="nova-scroll"><table class="nova-table"><thead><tr><th>Nome</th><th>Registros</th></tr></thead><tbody>
        @forelse($snapshot[$key] as $g)<tr><td>{{ $g['label'] }}</td><td>{{ $fmt($g['records']) }}</td></tr>@empty<tr><td colspan="2">Sem registros.</td></tr>@endforelse
        </tbody></table></div></article>
    @endforeach
    </div>
    <p class="note">Consulta somente leitura, sem alteração de clientes, planos, assinaturas ou permissões da NOVA. Nenhum e-mail, hash, token, identidade de provedor ou metadado de auditoria é consultado.</p>
@endif
@endsection
