@extends('auth.layout')
@section('title','Operações Docker')
@section('subtitle','Comandos restritos aos serviços autorizados, com confirmação e registro de resultado.')
@section('content')
@php
    $snapshot=$data['snapshot']??null;
    $ready=($data['sourceState']??'')==='READY';
    $pending=$data['pending']??[];
    $events=$snapshot['history']??[];
    $busy=count($pending)>0||count(array_filter($events,fn($e)=>$e['outcome']==='RUNNING'))>0;
    $words=['START'=>'INICIAR','STOP'=>'PARAR','RESTART'=>'REINICIAR'];
    $names=['nova-webui'=>'Open WebUI','nova-searxng'=>'SearXNG'];
    $states=['RUNNING'=>'Em execução','EXITED'=>'Parado','CREATED'=>'Criado','PAUSED'=>'Pausado','RESTARTING'=>'Reiniciando','UNKNOWN'=>'Desconhecido'];
    $outcomes=['SUCCESS'=>'Confirmada','UNKNOWN'=>'Resultado incerto','REJECTED'=>'Recusada','RUNNING'=>'Em andamento'];
@endphp
<div class="section-title">
    <h2>Executor administrativo</h2><a class="button" href="{{ route('operations') }}">Atualizar</a>
</div>
<article class="panel detail">
    <span class="pill {{ $ready?'good':'warn' }}">{{ $ready?'Executor disponível':'Executor indisponível ou desatualizado' }}</span>
    @if($snapshot)<p class="note">Última comunicação: {{ \Carbon\Carbon::createFromTimestamp($snapshot['updatedAt'],'America/Porto_Velho')->format('d/m/Y H:i:s') }} · Porto Velho</p>@endif
    @if(count($pending)>0)<p class="note">Aguardando executor: {{ implode(', ',$pending) }}</p>@endif
    <p class="note">Parar ou reiniciar interrompe o serviço e pode afetar usuários conectados. O painel não permite alterações de imagens, volumes ou configuração.</p>
</article>
<div class="accounts-grid">
@foreach(($snapshot['services']??[]) as $svc)
    @php
        $target=$svc['target'];$state=$svc['state'];
        $choices=$state==='RUNNING'?['RESTART','STOP']:(in_array($state,['EXITED','CREATED'],true)?['START']:[]);
        $cooldown=false;
        foreach($events as $event)if($event['target']===$target&&$event['startedAt']!==null&&time()-$event['startedAt']<120)$cooldown=true;
    @endphp
    <article class="panel detail">
        <div class="section-title"><h3>{{ $names[$target]??$target }}</h3><span class="pill {{ $state==='RUNNING'?'good':'warn' }}">{{ $states[$state]??$state }}</span></div>
        <p class="muted">{{ $target }}</p>
        @if(!$ready||$busy||$cooldown||count($choices)===0)
            <p class="note">{{ $cooldown?'Aguarde o intervalo de 120 segundos.':($busy?'Aguarde o resultado da operação atual.':'Ações indisponíveis neste estado.') }}</p>
        @else
            @foreach($choices as $action)
                @php $phrase=$words[$action].' '.$target; @endphp
                <form method="POST" action="{{ route('operations.submit') }}" class="credentials ops-form">
                    @csrf
                    <input type="hidden" name="target" value="{{ $target }}">
                    <input type="hidden" name="action" value="{{ $action }}">
                    <label for="{{ $target }}-{{ $action }}">Digite <strong>{{ $phrase }}</strong> para confirmar</label>
                    <input id="{{ $target }}-{{ $action }}" name="confirmation" required maxlength="80" autocomplete="off" placeholder="{{ $phrase }}">
                    <button class="button {{ $action==='STOP'?'ops-danger':'' }}" type="submit">{{ ucfirst(mb_strtolower($words[$action])) }} serviço</button>
                </form>
            @endforeach
        @endif
    </article>
@endforeach
</div>
@if(!$snapshot)<p class="note">Aguardando a comunicação do executor local. Nenhum comando será aceito.</p>@endif
<section>
    <div class="section-title"><h2>Histórico de operações</h2><span>Últimos até 100 resultados</span></div>
    <div class="panel detail nova-scroll">
        <table class="nova-table">
            <thead><tr><th>Solicitação (hora local)</th><th>Administrador</th><th>Serviço / ação</th><th>Resultado</th></tr></thead>
            <tbody>
            @forelse(array_reverse($events) as $e)
                <tr><td>{{ \Carbon\Carbon::createFromTimestamp($e['createdAt'],'America/Porto_Velho')->format('d/m/Y H:i:s') }}<br><small>{{ substr($e['id'],0,8) }}</small></td><td>{{ $e['actor'] }}</td><td>{{ $e['target'] }}<br>{{ $words[$e['action']]??$e['action'] }}</td>
                <td><span class="pill {{ $e['outcome']==='SUCCESS'?'good':'warn' }}">{{ $outcomes[$e['outcome']]??$e['outcome'] }}</span><p class="note">{{ $e['message'] }}</p></td></tr>
            @empty
                <tr><td colspan="4">Nenhuma operação registrada pelo executor.</td></tr>
            @endforelse
            </tbody>
        </table>
    </div>
    <p class="note">PostgreSQL, Geo, n8n, Ollama, o próprio Control Center e os demais serviços continuam fora da lista de operações. A confirmação do Docker não garante saúde funcional da aplicação.</p>
</section>
@endsection
