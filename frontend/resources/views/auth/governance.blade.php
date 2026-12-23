@extends('auth.layout')
@section('title','Gestão e alertas')
@section('subtitle','Acompanhamento de infraestrutura, planos e consumo observado dos clientes NOVA.')
@section('content')
<div class="section-title"><h2>Central de alertas</h2><a class="button" href="{{ route('governance') }}">Atualizar</a></div>
@if(!$data)
    <article class="panel detail"><span class="pill warn">Módulo indisponível</span><p>Não foi possível acessar o banco local de governança.</p></article>
@else
@php
    $c=$data['consumption'];$s=$data['settings'];$live=$c['sourceState']==='LIVE';$ready=$data['evaluatorState']==='READY';
    $date=fn($ts)=>$ts===null?'—':\Carbon\Carbon::createFromTimestamp($ts,'America/Porto_Velho')->format('d/m/Y H:i:s');
    $fmt=fn($v)=>$v===null?'—':preg_replace('/\B(?=(\d{3})+(?!\d))/', '.', (string)$v);
    $stateNames=['OPEN'=>'Aberto','ACKNOWLEDGED'=>'Reconhecido','RESOLVED'=>'Encerrado'];
    $reasonNames=['BETA_DAILY'=>'Beta diário','MONTHLY_TOKENS'=>'Tokens mensais','PLAN_INACTIVE'=>'Plano inativo'];
@endphp
<article class="panel detail">
    <span class="pill {{ $ready?'good':'warn' }}">{{ $ready?'Avaliador disponível':'Avaliador indisponível ou desatualizado' }}</span>
    <p class="note">Última avaliação automática: {{ $date($data['lastEvaluationAt']) }} · Porto Velho · avaliações a cada 30 s. Coleta hardware: {{ $data['hardwareState'] }} · Coleta NOVA: {{ $c['sourceState'] }}.</p>
</article>
<div class="nova-stats">
    <article class="panel detail"><p class="muted">Alertas abertos</p><h2>{{ $fmt($data['openCount']) }}</h2></article>
    <article class="panel detail"><p class="muted">Reconhecidos, ainda ativos</p><h2>{{ $fmt($data['acknowledgedCount']) }}</h2></article>
    <article class="panel detail"><p class="muted">Clientes em atenção na amostra</p><h2>{{ $live?$fmt($c['flaggedCount']):'—' }}</h2></article>
    <article class="panel detail"><p class="muted">Clientes avaliados / cadastrados</p><h2>{{ $live?$fmt($c['sampledClients']).' / '.$fmt($c['totalClients']):'—' }}</h2></article>
</div>
<div class="section-title"><h2>Incidentes e reconhecimento</h2><span>Até 200 registros</span></div>
<div class="panel detail nova-scroll">
    <table class="nova-table"><thead><tr><th>Alerta / evidência</th><th>Aberto em</th><th>Última evidência</th><th>Estado</th><th>Ação</th></tr></thead><tbody>
    @forelse($data['incidents'] as $i)
        <tr><td><strong>{{ $i['code'] }}</strong><p class="note">{{ $i['message'] }}</p></td>
            <td>{{ $date($i['openedAt']) }}</td><td>{{ $date($i['lastSeenAt']) }}</td>
            <td><span class="pill {{ $i['state']==='RESOLVED'?'good':'warn' }}">{{ $stateNames[$i['state']]??$i['state'] }}</span>
                @if($i['acknowledgedAt']!==null)<p class="note">{{ $i['acknowledgedBy'] }} · {{ $date($i['acknowledgedAt']) }}</p>@endif
                @if($i['resolvedAt']!==null)<p class="note">Encerrado: {{ $date($i['resolvedAt']) }}</p>@endif
            </td>
            <td>@if($i['state']==='OPEN')<form method="POST" action="{{ route('governance.ack',['id'=>$i['id']]) }}">@csrf<button type="submit" class="button">Reconhecer</button></form>@else — @endif</td></tr>
    @empty<tr><td colspan="5">Nenhum incidente registrado.</td></tr>@endforelse
    </tbody></table>
    <p class="note">Reconhecer não encerra o incidente. O encerramento representa que a condição deixou de ser observada; ausência de dados de hardware não comprova recuperação. Nenhuma ação automática nos serviços.</p>
</div>
<div class="section-title"><h2>Limiares configuráveis</h2><span>Somente alertas locais</span></div>
<article class="panel detail">
    <form method="POST" action="{{ route('governance.settings') }}" class="credentials">
        @csrf
        <input type="hidden" name="revision" value="{{ $s['revision'] }}">
        <div class="form-grid">
        @foreach(['cpu'=>'CPU (%)','memory'=>'Memória RAM (%)','disk'=>'Disco raiz (%)','gpuTemp'=>'GPU temperatura (°C)','vram'=>'VRAM (%)','dailyBeta'=>'Uso beta diário (% do limite)','monthlyTokens'=>'Tokens mensais (% do limite)'] as $field=>$label)
            <label for="rule-{{ $field }}">{{ $label }}<input required id="rule-{{ $field }}" name="{{ $field }}" type="number" min="{{ $field==='gpuTemp'?30:1 }}" max="100" value="{{ $s['thresholds'][$field] }}"></label>
        @endforeach
        </div>
        <button class="button primary" type="submit">Salvar limites de alerta</button>
        <p class="note">Os limiares são valores operacionais configuráveis, não limites físicos de segurança nem alteração das cotas da NOVA. Revisão {{ $s['revision'] }} · {{ $s['updatedBy'] }}.</p>
    </form>
</article>
<div class="section-title"><h2>Consumo por plano e clientes</h2><span>Dados observados, não cobrança</span></div>
@if(!$live)
    <article class="panel detail"><span class="pill warn">Amostra indisponível</span><p>Sem inferir consumo zero ou situação atual.</p></article>
@else
    <p class="note">Amostra de {{ $c['localDay'] }}, mês iniciado em {{ $c['monthStart'] }}. Avaliação limitada aos até 500 clientes mais recentes; tokens conhecidos podem estar incompletos. Apenas código beta é comparado ao limite diário. Limites nulos ou não positivos não são avaliados.</p>
    <article class="panel detail nova-scroll">
        <table class="nova-table"><thead><tr><th>Plano associado</th><th>Clientes na amostra</th><th>Registros beta hoje</th><th>Tokens conhecidos no mês</th><th>Clientes com tokens observados</th><th>Em atenção</th></tr></thead><tbody>
        @forelse($c['plans'] as $p)
            <tr><td>{{ $p['code'] }}</td><td>{{ $fmt($p['clients']) }}</td><td>{{ $fmt($p['betaAcceptedToday']) }}</td><td>{{ $fmt($p['observedTokens']) }}</td><td>{{ $fmt($p['clientsWithTokenEvidence']) }}</td><td>{{ $fmt($p['flagged']) }}</td></tr>
        @empty<tr><td colspan="6">Sem clientes na amostra.</td></tr>@endforelse
        </tbody></table>
    </article>
    <div class="section-title"><h3>Clientes em atenção</h3><span>{{ $c['flaggedCount'] }}</span></div>
    <article class="panel detail nova-scroll">
        <table class="nova-table"><thead><tr><th>Cliente / referência</th><th>Plano</th><th>Beta hoje / limite</th><th>Tokens conhecidos / limite</th><th>Motivos</th></tr></thead><tbody>
        @forelse($c['flagged'] as $u)
            <tr><td>{{ $u['displayName']?:'—' }}<br><small>{{ $u['reference'] }}</small></td><td>{{ $u['planCode']??'—' }}</td>
                <td>{{ $fmt($u['betaAcceptedToday']) }} / {{ $fmt($u['dailyLimit']) }}</td><td>{{ $fmt($u['observedTokens']) }} / {{ $fmt($u['monthlyLimit']) }}</td>
                <td>@foreach($u['reasons'] as $reason)<span class="pill warn">{{ $reasonNames[$reason]??$reason }}</span> @endforeach</td></tr>
        @empty<tr><td colspan="5">Nenhum sinal identificado na amostra disponível. Isso não confirma saldo ou autorização.</td></tr>@endforelse
        </tbody></table>
    </article>
@endif
<div class="section-title"><h2>Registrar acompanhamento</h2><span>Notas internas do Control Center</span></div>
@if($live)
    <div class="accounts-grid">
    @foreach(['CLIENT'=>'Cliente','PLAN'=>'Plano'] as $type=>$label)
        @php $options=$type==='CLIENT'?$c['clientChoices']:$c['planChoices']; @endphp
        <article class="panel detail">
            <h3>{{ $label }}</h3>
            @if(count($options)>0)
            <form method="POST" action="{{ route('governance.followup') }}" class="credentials">
                @csrf
                <input type="hidden" name="subjectType" value="{{ $type }}"><input type="hidden" name="snapshotAt" value="{{ $c['collectedAt'] }}">
                <label>Registro observado <select name="reference" required><option value="">Selecione</option>@foreach($options as $o)<option value="{{ $o['reference'] }}">{{ $o['label'] }}</option>@endforeach</select></label>
                <label>Observação interna <textarea name="note" required maxlength="500" rows="3" placeholder="Descreva o acompanhamento, sem inserir informações sensíveis."></textarea></label>
                <button class="button" type="submit">Registrar acompanhamento</button>
            </form>
            @else<p class="note">Nenhum registro identificável nesta amostra.</p>@endif
        </article>
    @endforeach
    </div>
    <p class="note">A referência abreviada e o código vinculam a nota à amostra, não a um identificador permanente. Se a amostra mudar antes de salvar, atualize e confirme novamente. Sem alteração de clientes ou planos.</p>
@else<p class="note">Aguarde dados reais recentes antes de registrar nova observação.</p>@endif
<article class="panel detail nova-scroll">
    <h3>Últimos acompanhamentos</h3>
    <table class="nova-table"><thead><tr><th>Quando / por quem</th><th>Registro da amostra (UTC)</th><th>Plano</th><th>Observação</th></tr></thead><tbody>
    @forelse($data['followups'] as $f)
        <tr><td>{{ $date($f['createdAt']) }}<br><small>{{ $f['actor'] }}</small></td><td>{{ $f['subjectType']==='CLIENT'?'Cliente':'Plano' }}: {{ $f['reference'] }}<br><small>{{ $f['snapshotAt'] }}</small></td>
            <td>{{ $f['planCode']??'—' }}</td><td>{{ $f['note'] }}</td></tr>
    @empty<tr><td colspan="4">Nenhuma nota cadastrada.</td></tr>@endforelse
    </tbody></table>
</article>
@endif
@endsection
