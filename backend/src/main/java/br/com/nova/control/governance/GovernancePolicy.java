package br.com.nova.control.governance;

import br.com.nova.control.Snapshot;
import br.com.nova.control.clients.NovaSnapshot;
import br.com.nova.control.clients.NovaSnapshotService;
import java.math.BigInteger;
import java.time.Instant;
import java.util.*;
import static br.com.nova.control.governance.GovernanceModels.*;

public final class GovernancePolicy {
    private GovernancePolicy(){}
    private static final BigInteger HUNDRED=BigInteger.valueOf(100);
    static boolean atThreshold(BigInteger amount,long limit,int threshold){
        return amount!=null&&amount.signum()>=0&&limit>0&&amount.multiply(HUNDRED).compareTo(BigInteger.valueOf(limit).multiply(BigInteger.valueOf(threshold)))>=0;
    }
    static BigInteger knownTokens(NovaSnapshot.Client c){
        BigInteger i=c.inputTokens(),o=c.outputTokens();
        if(i!=null&&i.signum()<0)i=null;
        if(o!=null&&o.signum()<0)o=null;
        if(i==null&&o==null)return null;
        return (i==null?BigInteger.ZERO:i).add(o==null?BigInteger.ZERO:o);
    }
    private static String code(String x){return x==null||x.isBlank()?"(sem plano identificado)":x;}
    private static final class Group {
        long clients,beta,evidence,flagged;
        BigInteger tokens=BigInteger.ZERO;
    }
    public static Consumption consumption(NovaSnapshotService.Result result,Thresholds t){
        if(!"LIVE".equals(result.sourceState())||result.snapshot()==null)
            return new Consumption(result.sourceState(),null,null,null,0,0,0,List.of(),List.of(),List.of(),List.of());
        NovaSnapshot s=result.snapshot();
        Map<String,Group> groups=new TreeMap<>();
        List<Review> flagged=new ArrayList<>();
        Map<String,Long> refs=new HashMap<>(),codes=new HashMap<>();
        for(var c:s.users())if(c.reference()!=null)refs.merge(c.reference(),1L,Long::sum);
        for(var p:s.plans())if(p.code()!=null)codes.merge(p.code(),1L,Long::sum);
        List<Choice> clients=new ArrayList<>(),plans=new ArrayList<>();
        for(var p:s.plans())if(p.code()!=null&&!p.code().isBlank()&&codes.get(p.code())==1L)
            plans.add(new Choice(p.code(),(p.name()==null?"":p.name())+" · "+p.code()));
        for(var c:s.users()){
            String plan=code(c.planCode());Group g=groups.computeIfAbsent(plan,k->new Group());
            g.clients++;g.beta+=Math.max(0,c.betaAcceptedToday());
            BigInteger tokens=knownTokens(c);
            if(tokens!=null){g.tokens=g.tokens.add(tokens);g.evidence++;}
            List<String> reasons=new ArrayList<>();
            if("beta".equals(c.planCode())&&c.dailyLimit()!=null&&atThreshold(BigInteger.valueOf(c.betaAcceptedToday()),c.dailyLimit(),t.dailyBeta()))
                reasons.add("BETA_DAILY");
            if(c.monthlyLimit()!=null&&atThreshold(tokens,c.monthlyLimit(),t.monthlyTokens()))
                reasons.add("MONTHLY_TOKENS");
            if(Boolean.FALSE.equals(c.planActive()))reasons.add("PLAN_INACTIVE");
            if(!reasons.isEmpty()){
                g.flagged++;
                flagged.add(new Review(c.reference(),c.displayName(),c.planCode(),c.betaAcceptedToday(),c.dailyLimit(),
                    tokens==null?null:tokens.toString(),c.monthlyLimit(),List.copyOf(reasons)));
            }
            if(c.reference()!=null&&c.reference().matches("[0-9a-f]{8}-[0-9a-f]{4}")&&refs.get(c.reference())==1L)
                clients.add(new Choice(c.reference(),(c.displayName()==null?"":c.displayName())+" · "+c.reference()+" · "+plan));
        }
        List<PlanReview> report=groups.entrySet().stream().map(e->{
            Group g=e.getValue();return new PlanReview(e.getKey(),g.clients,g.beta,g.evidence==0?null:g.tokens.toString(),g.evidence,g.flagged);
        }).toList();
        return new Consumption("LIVE",s.collectedAt(),s.localDay(),s.monthStart(),s.summary().userCount(),s.users().size(),
            flagged.size(),List.copyOf(flagged),report,List.copyOf(clients),List.copyOf(plans));
    }
    private static void add(List<Observation> out,String code,String level,String message,boolean active,long at){
        out.add(new Observation(code,level,message,active,at));
    }
    private static Double ratio(Number used,Number total){
        if(used==null||total==null)return null;
        double u=used.doubleValue(),t=total.doubleValue();
        return Double.isFinite(u)&&Double.isFinite(t)&&u>=0&&t>0&&u<=t?100*u/t:null;
    }
    private static void metric(List<Observation> out,String code,String label,Double value,int threshold,String unit,long at){
        if(value==null||!Double.isFinite(value)||value<0)return;
        add(out,code,"WARNING",String.format(Locale.ROOT,"%s: %.1f %s (limiar %d %s).",label,value,unit,threshold,unit),value>=threshold,at);
    }
    private static Double max(List<Double> values){
        return values.stream().filter(Objects::nonNull).filter(Double::isFinite).max(Double::compareTo).orElse(null);
    }
    public static List<Observation> evaluate(br.com.nova.control.Overview host,NovaSnapshotService.Result nova,Thresholds t,long now){
        List<Observation> out=new ArrayList<>();
        boolean live="LIVE".equals(host.sourceState())&&host.metrics()!=null;
        add(out,"HOST_SOURCE","WARNING","Coleta de hardware indisponível, simulada ou desatualizada.",!live,now);
        if(live){
            Snapshot s=host.metrics();long at=Instant.parse(s.collectedAt()).getEpochSecond();
            metric(out,"CPU","CPU",s.host().cpuPercent(),t.cpu(),"%",at);
            metric(out,"MEMORY","RAM",ratio(s.host().memoryUsedBytes(),s.host().memoryTotalBytes()),t.memory(),"%",at);
            metric(out,"DISK","Disco raiz",ratio(s.host().diskUsedBytes(),s.host().diskTotalBytes()),t.disk(),"%",at);
            add(out,"GPU_SOURCE","WARNING","Telemetria NVIDIA indisponível.",!s.gpu().available(),at);
            if(s.gpu().available()&&!s.gpu().devices().isEmpty()){
                metric(out,"GPU_TEMP","Maior temperatura observada entre GPUs",max(s.gpu().devices().stream().map(Snapshot.Device::temperatureC).toList()),t.gpuTemp(),"°C",at);
                metric(out,"VRAM","Maior ocupação observada de VRAM",max(s.gpu().devices().stream().map(d->ratio(d.memoryUsedMiB(),d.memoryTotalMiB())).toList()),t.vram(),"%",at);
            }
            add(out,"DOCKER_SOURCE","WARNING","Coleta Docker indisponível.",!s.docker().available(),at);
            if(s.docker().available())for(var service:s.docker().services()){
                if("UNKNOWN".equals(service.status()))continue;
                boolean bad=(service.expected()&&!"RUNNING".equals(service.status()))||"unhealthy".equals(service.health());
                // Unknown/starting health must not resolve a previously unhealthy service merely due to lack of evidence.
                if(!bad&&("unknown".equals(service.health())||"starting".equals(service.health())))continue;
                add(out,"DOCKER:"+service.name(),"WARNING",service.name()+" — "+service.status()+" / "+service.health()+".",bad,at);
            }
            add(out,"OLLAMA","WARNING","Ollama não respondeu à coleta.",!s.ollama().available(),at);
        }
        boolean clientsLive="LIVE".equals(nova.sourceState())&&nova.snapshot()!=null;
        add(out,"NOVA_SOURCE","WARNING","Coleta administrativa NOVA indisponível ou desatualizada.",!clientsLive,now);
        if(clientsLive){
            var c=consumption(nova,t);long at=Instant.parse(c.collectedAt()).getEpochSecond();
            for(String reason:List.of("BETA_DAILY","MONTHLY_TOKENS","PLAN_INACTIVE")){
                long count=c.flagged().stream().filter(x->x.reasons().contains(reason)).count();
                String label=switch(reason){case "BETA_DAILY"->"registros beta diários próximos/acima do limite configurado";case "MONTHLY_TOKENS"->"tokens conhecidos próximos/acima do limite mensal configurado";default->"plano associado marcado como inativo";};
                add(out,"CLIENT_"+reason,"WARNING",count+" cliente(s) da amostra com "+label+".",count>0,at);
            }
        }
        return List.copyOf(out);
    }
}
