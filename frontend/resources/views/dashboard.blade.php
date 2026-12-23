@php
    $m = $data['metrics'] ?? null;
    $state = $data['sourceState'] ?? 'UNAVAILABLE';
    $demo = ($m['mode'] ?? null) === 'DEMO';
    $stale = $state === 'STALE';
    $host = $m['host'] ?? [];
    $docker = $m['docker'] ?? [];
    $ollama = $m['ollama'] ?? [];
    $summary = ($docker['available'] ?? false) ? ($data['summary'] ?? []) : [];
    $fmt = fn($n,$p=1) => is_numeric($n) ? number_format((float)$n,$p,',','.') : '—';
    $pct = fn($used,$total) => is_numeric($used) && is_numeric($total) && $total>0 ? 100*$used/$total : null;
    $ram = $pct($host['memoryUsedBytes']??null,$host['memoryTotalBytes']??null);
    $disk = $pct($host['diskUsedBytes']??null,$host['diskTotalBytes']??null);
    $gib = fn($v) => is_numeric($v) ? number_format($v/1073741824,1,',','.').' GiB' : '—';
    $bar = fn($v) => is_numeric($v) ? max(0,min(100,(float)$v)) : 0;
    $uptime = $host['uptimeSeconds'] ?? null;
    $uptimeText = is_numeric($uptime) ? floor($uptime/86400).'d '.floor(($uptime%86400)/3600).'h '.floor(($uptime%3600)/60).'min' : '—';
    $stateLabel = ['LIVE'=>'Dados reais','DEMO'=>'Demonstração','STALE'=>'Desatualizado','UNAVAILABLE'=>'Indisponível','INVALID'=>'Inválido'][$state]??'Desconhecido';
    $healthLabel = ['OK'=>'Operacional','ATTENTION'=>'Atenção','UNKNOWN'=>'Não verificado'][$data['health']??'UNKNOWN']??'Não verificado';
    $cards = [
        ['title'=>'Processador', 'value'=>$host['cpuPercent']??null,'detail'=>($host['logicalCpus']??'—').' CPUs lógicas · carga '.$fmt($host['load1']??null,2),'tone'=>'cyan'],
        ['title'=>'Memória RAM', 'value'=>$ram,'detail'=>$gib($host['memoryUsedBytes']??null).' / '.$gib($host['memoryTotalBytes']??null),'tone'=>'violet'],
        ['title'=>'Disco raiz', 'value'=>$disk,'detail'=>$gib($host['diskUsedBytes']??null).' / '.$gib($host['diskTotalBytes']??null),'tone'=>'blue'],
    ];
@endphp
<!doctype html>
<html lang="pt-BR">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta http-equiv="refresh" content="20">
    <title>NOVA Control Center</title>
    <link rel="stylesheet" href="{{ asset('css/dashboard.css') }}">
</head>
<body>
<div class="shell">
    <aside class="sidebar">
        <div class="brand"><span class="logo">N</span><div><strong>NOVA</strong><small>Control Center</small></div></div>
        <nav aria-label="Navegação">
            <a class="selected" href="#overview">Visão geral</a>
            <a href="{{ route('history') }}">Histórico e gráficos</a>
            <a href="#hardware">Hardware</a>
            <a href="#services">Serviços Docker</a>
            <a href="#ollama">Ollama</a>
            <a href="#alerts">Alertas</a>
        @include('partials.auth-links')
        </nav>
        @include('partials.session')
        <div class="sidebar-foot"><span class="dot neutral"></span> Monitoramento protegido<br><small>v5.0 · Projeto UNIBF</small></div>
    </aside>
    <main id="overview">
        <header class="topbar">
            <div><p class="eyebrow">INFRAESTRUTURA / MONITORAMENTO</p><h1>Visão geral</h1><p class="muted">Acompanhe os recursos e serviços da NOVA.</p></div>
            <div class="actions"><span class="pill {{ $state==='LIVE'?'good':'warn' }}"><span class="dot"></span>{{ $stateLabel }}</span><a class="button" href="{{ route('dashboard') }}">Atualizar</a></div>
        </header>
        @if($demo)
            <div class="banner warn"><strong>Modo demonstração.</strong> Estes valores são simulados e não descrevem seu servidor.</div>
        @endif
        @if($stale || !$m)
            <div class="banner warn"><strong>{{ $data['message'] ?? 'Dados não disponíveis.' }}</strong> @if($stale) Os valores abaixo são da última amostra e podem não refletir o estado atual. @endif</div>
        @endif
        <section class="status-bar">
            <div><span class="muted">Estado da coleta</span><strong>{{ $healthLabel }}</strong></div>
            <div><span class="muted">Última coleta (UTC)</span><strong>{{ $m['collectedAt'] ?? '—' }}</strong></div>
            <div><span class="muted">Idade da amostra</span><strong>{{ isset($data['ageSeconds']) ? $data['ageSeconds'].' s' : '—' }}</strong></div>
            <div><span class="muted">Uptime do host</span><strong>{{ $uptimeText }}</strong></div>
        </section>
        <section id="hardware">
            <div class="section-title"><h2>Hardware</h2><span>Recursos do host Linux</span></div>
            <div class="metrics-grid">
                @foreach($cards as $c)
                    <article class="panel metric">
                        <p>{{ $c['title'] }}</p>
                        <div class="big">{{ $fmt($c['value']) }}<small>{{ is_numeric($c['value'])?'%':'' }}</small></div>
                        <div class="track"><span class="{{ $c['tone'] }}" style="width:{{ $bar($c['value']) }}%"></span></div>
                        <span class="muted">{{ $c['detail'] }}</span>
                    </article>
                @endforeach
            </div>
            <div class="gpu-grid">
                @forelse(($m['gpu']['devices'] ?? []) as $gpu)
                    <article class="panel gpu">
                        <div class="section-title"><h3>{{ $gpu['name'] }}</h3><span>GPU {{ $gpu['index'] }}</span></div>
                        <div class="gpu-stats"><div><span class="muted">Utilização</span><div class="medium">{{ $fmt($gpu['utilizationPercent'] ?? null) }}{{ is_numeric($gpu['utilizationPercent'] ?? null) ? '%' : '' }}</div></div><div><span class="muted">Temperatura</span><div class="medium">{{ $fmt($gpu['temperatureC'] ?? null, 0) }}{{ is_numeric($gpu['temperatureC'] ?? null) ? ' °C' : '' }}</div></div><div><span class="muted">VRAM (MiB)</span><div class="medium">{{ $fmt($gpu['memoryUsedMiB'] ?? null, 0) }} / {{ $fmt($gpu['memoryTotalMiB'] ?? null, 0) }}</div></div></div>
                        <div class="track"><span class="cyan" style="width:{{ $bar($pct($gpu['memoryUsedMiB']??null,$gpu['memoryTotalMiB']??null)) }}%"></span></div>
                    </article>
                @empty
                    <article class="panel gpu"><h3>GPU NVIDIA</h3><p class="muted">Sem telemetria GPU disponível. Verifique nvidia-smi no host.</p></article>
                @endforelse
            </div>
        </section>
        <section id="services">
            <div class="section-title"><h2>Serviços Docker</h2><span>{{ $docker['available']??false?'Docker acessível':'Consulta indisponível' }}</span></div>
            <div class="summary-grid">
                <div class="panel mini"><span>Monitorados</span><strong>{{ $summary['tracked']??'—' }}</strong></div>
                <div class="panel mini"><span>Em execução</span><strong>{{ $summary['running']??'—' }}</strong></div>
                <div class="panel mini"><span>Healthcheck saudável</span><strong>{{ $summary['healthy']??'—' }}</strong></div>
                <div class="panel mini"><span>Requerem atenção</span><strong>{{ $summary['attention']??'—' }}</strong></div>
            </div>
            <div class="panel table-wrap"><table><thead><tr><th>Container</th><th>Estado Docker</th><th>Healthcheck</th><th>CPU</th><th>RAM</th></tr></thead><tbody>
            @forelse($docker['services']??[] as $service)
                @php
                    $s = $service['status'];
                    $label = ['RUNNING'=>'Em execução','STOPPED'=>'Parado','NOT_FOUND'=>'Não encontrado','UNKNOWN'=>'Desconhecido'][$s]??'Desconhecido';
                    $health = ['healthy'=>'Saudável','unhealthy'=>'Falha','starting'=>'Iniciando','none'=>'Sem healthcheck','unknown'=>'Desconhecido'][$service['health']]??'Desconhecido';
                @endphp
                <tr><td><strong>{{ $service['name'] }}</strong>@if(!$service['expected'])<small class="muted optional">Opcional</small>@endif</td>
                    <td><span class="pill {{ $s==='RUNNING'?'good':(($s==='NOT_FOUND'&&!$service['expected'])?'neutral':'warn') }}"><span class="dot"></span>{{ $label }}</span></td>
                    <td>{{ $health }}</td><td>{{ is_numeric($service['cpuPercent']??null)?$fmt($service['cpuPercent']).'%':'—' }}</td><td>{{ is_numeric($service['memoryPercent']??null)?$fmt($service['memoryPercent']).'%':'—' }}</td></tr>
            @empty
                <tr><td colspan="5" class="muted">Aguardando dados do coletor.</td></tr>
            @endforelse
            </tbody></table></div>
            <p class="note">Em execução não significa que a aplicação está saudável. Healthcheck depende da configuração do container.</p>
        </section>
        <section class="lower-grid">
            <article id="ollama" class="panel detail">
                <div class="section-title"><h2>Ollama</h2><span class="pill {{ ($ollama['available']??false)?'good':'warn' }}">{{ ($ollama['available']??false)?'Respondendo':'Não verificado' }}</span></div>
                <div class="gpu-stats"><div><p class="muted">Modelos instalados</p><p class="medium">{{ $ollama['installedCount']??'—' }}</p></div><div><p class="muted">Modelos carregados</p><p class="medium">{{ $ollama['loadedCount']??'—' }}</p></div></div>
                <h3>Carregados na memória</h3>
                @forelse($ollama['loadedModels']??[] as $model)<p class="model">{{ $model }}</p>@empty<p class="muted">Nenhum modelo informado.</p>@endforelse
            </article>
            <article id="alerts" class="panel detail">
                <div class="section-title"><h2>Alertas da amostra</h2><span>{{ count($data['signals']??[]) }}</span></div>
                @forelse($data['signals']??[] as $signal)<div class="alert"><span class="dot"></span>{{ $signal['message'] }}</div>@empty<p class="muted">{{ $m?'Nenhum alerta nas métricas verificadas.':'Não há telemetria para avaliar alertas.' }}</p>@endforelse
                <p class="note">Limites iniciais: CPU e RAM ≥ 90%, disco raiz ≥ 85%. Não são notificações persistentes.</p>
            </article>
        </section>
        <footer>Java 21 · Spring Boot · PHP 8.4 · Laravel · Linux & Docker <span>Atualização a cada 20 segundos</span></footer>
    </main>
</div>
</body>
</html>
