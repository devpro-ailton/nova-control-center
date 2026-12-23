@extends('auth.layout')
@section('title','Auditoria')
@section('subtitle','Eventos de autenticação e administração de contas do Control Center.')
@section('content')
@php $date=fn($v)=>(new DateTimeImmutable('@'.(int)$v))->setTimezone(new DateTimeZone('America/Porto_Velho'))->format('d/m/Y H:i:s'); @endphp
<section>
    <div class="section-title"><h2>Eventos recentes</h2><span>Até 100 registros · retenção 90 dias</span></div>
    <div class="panel table-wrap"><table><thead><tr><th>Data e hora</th><th>Usuário</th><th>Ação</th><th>Alvo</th><th>Resultado</th></tr></thead><tbody>
    @forelse($events as $event)
        <tr><td>{{ $date($event['timestamp']) }}</td><td>{{ $event['actor'] }}</td><td>{{ $event['action'] }}</td><td>{{ $event['target'] }}</td><td><span class="pill {{ $event['outcome']==='SUCCESS'?'good':'warn' }}">{{ $event['outcome']==='SUCCESS'?'Sucesso':'Negado' }}</span></td></tr>
    @empty
        <tr><td colspan="5" class="muted">Nenhum evento registrado.</td></tr>
    @endforelse
    </tbody></table></div>
    <p class="note">Não registra senhas, tokens, prompts ou dados dos clientes da NOVA. Horário local de Porto Velho.</p>
</section>
@endsection
