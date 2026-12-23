@php
    $periods=['1h'=>'1 hora','24h'=>'24 horas','7d'=>'7 dias','30d'=>'30 dias'];
    $fmt=fn($v,$n=1)=>is_numeric($v)?number_format((float)$v,$n,',','.'):'—';
    $date=fn($v)=>is_numeric($v)?(new DateTimeImmutable('@'.(int)$v))->setTimezone(new DateTimeZone('America/Porto_Velho'))->format('d/m/Y H:i:s'):'—';
    $json=fn($v)=>json_encode($v,JSON_HEX_TAG|JSON_HEX_AMP|JSON_INVALID_UTF8_SUBSTITUTE);
    $hostChart=['points'=>$data['host']??[],'series'=>[
        ['key'=>'cpuPercent','label'=>'CPU','color'=>'#2dd4bf'],
        ['key'=>'memoryPercent','label'=>'RAM','color'=>'#a78bfa'],
        ['key'=>'diskPercent','label'=>'Disco','color'=>'#60a5fa']
    ],'unit'=>'%','max'=>100,'period'=>$period];
    $bucket=$data['bucketSeconds']??null;
    $bucketLabel=is_numeric($bucket)?($bucket>=3600?($bucket/3600).' h':($bucket/60).' min'):'—';
@endphp
<!doctype html>
<html lang="pt-BR">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Histórico · NOVA Control Center</title>
    <link rel="stylesheet" href="{{ asset('css/dashboard.css') }}">
    <script defer src="{{ asset('js/history.js') }}"></script>
</head>
<body>
<div class="shell">
    <aside class="sidebar">
        <div class="brand"><span class="logo">N</span><div><strong>NOVA</strong><small>Control Center</small></div></div>
        <nav aria-label="Navegação">
            <a href="{{ route('dashboard') }}">Visão geral</a>
            <a class="selected" href="{{ route('history',['period'=>$period]) }}">Histórico e gráficos</a>
            <a href="#gpu">GPU</a>
            <a href="#services">Disponibilidade</a>
            <a href="#episodes">Alertas históricos</a>
        @include('partials.auth-links')
        </nav>
        @include('partials.session')
        <div class="sidebar-foot"><span class="dot neutral"></span> Monitoramento protegido<br><small>v5.0 · Projeto UNIBF</small></div>
    </aside>
    <main>
        <header class="topbar">
            <div><p class="eyebrow">INFRAESTRUTURA / HISTÓRICO</p><h1>Histórico de métricas</h1><p class="muted">Acompanhe o comportamento dos recursos da NOVA ao longo do tempo.</p></div>
            <div class="actions"><a class="button" href="{{ route('history',['period'=>$period]) }}">Atualizar</a></div>
        </header>
        <div class="period-bar" role="navigation" aria-label="Período do histórico">
            @foreach($periods as $key=>$label)
                <a href="{{ route('history',['period'=>$key]) }}" class="period-button {{ $key===$period?'active':'' }}" @if($key===$period) aria-current="page" @endif>{{ $label }}</a>
            @endforeach
        </div>
        @if(!$data)
            <div class="banner warn"><strong>Histórico indisponível.</strong> Verifique a API Java e o volume de dados da V2. A visão geral continua independente do histórico.</div>
        @else
            <div class="status-bar history-status">
                <div><span class="muted">Amostras reais no período</span><strong>{{ $fmt($data['sampleCount'],0) }}</strong></div>
                <div><span class="muted">Última amostra no período</span><strong>{{ $date($data['latestTimestamp']??null) }}</strong></div>
                <div><span class="muted">Resolução do gráfico</span><strong>{{ $bucketLabel }}</strong></div>
                <div><span class="muted">Retenção de métricas</span><strong>{{ $data['retentionDays'] }} dias</strong></div>
            </div>
            @if($data['sampleCount']===0)
                <div class="banner warn">O histórico começará a aparecer após o registro de novas amostras reais. Não há preenchimento retroativo.</div>
            @endif
            <section>
                <div class="section-title"><h2>Recursos do host</h2><span>Média por intervalo · %</span></div>
                <article class="panel chart-panel">
                    <div class="chart-legend"><span><i style="background:#2dd4bf"></i>CPU</span><span><i style="background:#a78bfa"></i>RAM</span><span><i style="background:#60a5fa"></i>Disco raiz</span></div>
                    <canvas class="metric-chart" role="img" aria-label="Série histórica de CPU, RAM e disco" data-chart="{{ $json($hostChart) }}"></canvas>
                    <noscript><p class="muted">Ative JavaScript para visualizar o gráfico. Os registros de disponibilidade e alertas continuam acessíveis.</p></noscript>
                </article>
                <p class="note">Lacunas indicam ausência de amostras, não utilização zero. Horários locais: Porto Velho (America/Porto_Velho).</p>
            </section>
            <section id="gpu">
                <div class="section-title"><h2>Histórico das GPUs</h2><span>Dispositivos observados no período</span></div>
                @forelse($data['gpus']??[] as $gpu)
                    @php
                        $gpuChart=['points'=>$gpu['points'],'series'=>[
                            ['key'=>'utilizationPercent','label'=>'GPU','color'=>'#2dd4bf'],
                            ['key'=>'vramPercent','label'=>'VRAM','color'=>'#a78bfa']
                        ],'unit'=>'%','max'=>100,'period'=>$period];
                        $tempChart=['points'=>$gpu['points'],'series'=>[
                            ['key'=>'temperatureC','label'=>'Temperatura','color'=>'#edb967']
                        ],'unit'=>'°C','max'=>100,'period'=>$period];
                    @endphp
                    <article class="panel detail gpu-history">
                        <div class="section-title"><h3>{{ $gpu['name'] }}</h3><span>GPU {{ $gpu['index'] }}</span></div>
                        <div class="gpu-charts">
                            <div class="chart-sub"><h3>Utilização e VRAM (%)</h3><div class="chart-legend"><span><i style="background:#2dd4bf"></i>GPU</span><span><i style="background:#a78bfa"></i>VRAM</span></div><canvas class="metric-chart small" role="img" aria-label="Histórico de utilização e VRAM" data-chart="{{ $json($gpuChart) }}"></canvas></div>
                            <div class="chart-sub"><h3>Temperatura (°C)</h3><div class="chart-legend"><span><i style="background:#edb967"></i>Temperatura</span></div><canvas class="metric-chart small" role="img" aria-label="Histórico de temperatura" data-chart="{{ $json($tempChart) }}"></canvas></div>
                        </div>
                    </article>
                @empty
                    <article class="panel detail"><p class="muted">Nenhuma amostra de GPU disponível neste período.</p></article>
                @endforelse
            </section>
            <section id="services">
                <div class="section-title"><h2>Disponibilidade observada dos serviços</h2><span>Amostras válidas, não SLA</span></div>
                <div class="summary-grid service-observation">
                    <div class="panel mini"><span>Docker respondeu</span><strong>{{ ($data['observations']['samples']??0)>0?$fmt(100*$data['observations']['dockerResponded']/$data['observations']['samples']).'%':'—' }}</strong><small class="muted">{{ $data['observations']['dockerResponded']??0 }} amostras com resposta</small></div>
                    <div class="panel mini"><span>Ollama respondeu</span><strong>{{ ($data['observations']['samples']??0)>0?$fmt(100*$data['observations']['ollamaResponded']/$data['observations']['samples']).'%':'—' }}</strong><small class="muted">{{ $data['observations']['ollamaResponded']??0 }} amostras com resposta</small></div>
                </div>
                <div class="panel table-wrap"><table><thead><tr><th>Container</th><th>Em execução</th><th>Amostras</th><th>Desconhecidas</th><th>Healthcheck falhou</th></tr></thead><tbody>
                @forelse($data['services']??[] as $service)
                    <tr>
                        <td><strong>{{ $service['name'] }}</strong>@if(!($service['expected']??false))<small class="muted optional">Opcional</small>@endif</td>
                        <td><div class="avail"><span>{{ $fmt($service['runningPercent']) }}{{ is_numeric($service['runningPercent'])?'%':'' }}</span><div class="track"><span class="cyan" style="width:{{ is_numeric($service['runningPercent'])?max(0,min(100,$service['runningPercent'])):0 }}%"></span></div></div><small class="muted">{{ $service['running'] }} de {{ $service['known'] }} conhecidas</small></td>
                        <td>{{ $fmt($service['samples'],0) }}</td><td>{{ $fmt($service['unknown'],0) }}</td><td>{{ $fmt($service['unhealthy'],0) }}</td>
                    </tr>
                @empty
                    <tr><td colspan="5" class="muted">Ainda não há registros de serviços.</td></tr>
                @endforelse
                </tbody></table></div>
                <p class="note">A porcentagem é a proporção de amostras conhecidas em que o container estava em execução; não mede disponibilidade contínua nem garante a saúde da aplicação.</p>
            </section>
            <section id="episodes">
                <div class="section-title"><h2>Histórico de alertas</h2><span>Até 100 episódios mais relevantes</span></div>
                <div class="panel table-wrap"><table><thead><tr><th>Alerta</th><th>Estado observado</th><th>Primeira detecção</th><th>Última detecção</th><th>Encerrado em</th></tr></thead><tbody>
                @forelse($data['alerts']??[] as $alert)
                    <tr><td class="alert-message"><strong>{{ $alert['message'] }}</strong><small class="muted alert-code">{{ $alert['code'] }}</small></td>
                        <td><span class="pill {{ isset($alert['resolvedAt'])?'neutral':'warn' }}">{{ isset($alert['resolvedAt'])?'Encerrado':'Aberto' }}</span></td>
                        <td>{{ $date($alert['firstSeen']) }}</td><td>{{ $date($alert['lastSeen']) }}</td><td>{{ $date($alert['resolvedAt']??null) }}</td></tr>
                @empty
                    <tr><td colspan="5" class="muted">Nenhum episódio registrado neste período.</td></tr>
                @endforelse
                </tbody></table></div>
                <p class="note">Alertas repetidos são agrupados enquanto persistem; uma amostra sem informação não encerra automaticamente um alerta de recurso.</p>
            </section>
        @endif
        <footer>Java 21 · Spring Boot · H2 · PHP 8.4 · Laravel <span>Histórico desde a instalação da V2</span></footer>
    </main>
</div>
</body>
</html>
