package br.com.nova.control;

import java.io.InputStream;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class SnapshotService {
    private static final int MAX_BYTES = 256 * 1024;
    private static final Set<String> STATES=Set.of("RUNNING","STOPPED","NOT_FOUND","UNKNOWN");
    private static final Set<String> HEALTH=Set.of("healthy","unhealthy","starting","none","unknown");
    private final Path path;
    private final Clock clock;
    private final long staleSeconds;
    private final JsonMapper mapper=JsonMapper.builder().build();

    public SnapshotService(@Value("${ncc.metrics-file}") String path, Clock clock,
                           @Value("${ncc.stale-seconds}") long staleSeconds) {
        this.path=Path.of(path); this.clock=clock; this.staleSeconds=Math.max(30,staleSeconds);
    }

    public Overview overview() {
        if (!Files.isRegularFile(path)) return Overview.unavailable("UNAVAILABLE","Aguardando o coletor local.");
        try (InputStream stream=Files.newInputStream(path)) {
            byte[] bytes=stream.readNBytes(MAX_BYTES+1);
            if (bytes.length>MAX_BYTES) return Overview.unavailable("INVALID","Snapshot excede o limite permitido.");
            Snapshot s=mapper.readValue(bytes,Snapshot.class);
            validate(s);
            long age=Duration.between(Instant.parse(s.collectedAt()),clock.instant()).getSeconds();
            if (age < -10) return Overview.unavailable("INVALID","Horário de coleta está no futuro.");
            return summarize(s,Math.max(0,age));
        } catch (Exception ex) {
            return Overview.unavailable("INVALID","Não foi possível validar o snapshot.");
        }
    }
    private static void validate(Snapshot s) {
        if (s==null || s.schemaVersion()!=1 || !Set.of("LIVE","DEMO").contains(s.mode())
            || s.collectedAt()==null || s.host()==null || s.gpu()==null || s.docker()==null || s.ollama()==null
            || s.gpu().devices()==null || s.gpu().devices().size()>16
            || s.docker().services()==null || s.docker().services().size()>100
            || s.ollama().loadedModels()==null || s.ollama().loadedModels().size()>30) throw new IllegalArgumentException();
        var h=s.host();
        if (!validPct(h.cpuPercent()) || !validSize(h.memoryUsedBytes(),h.memoryTotalBytes())
                || !validSize(h.diskUsedBytes(),h.diskTotalBytes())) throw new IllegalArgumentException();
        for (var device:s.gpu().devices()) {
            if (device==null || device.name()==null || device.name().length()>100
                || !validPct(device.utilizationPercent())) throw new IllegalArgumentException();
        }
        Set<String> names=new HashSet<>();
        for (var c:s.docker().services()) {
            if (c==null || c.name()==null || !c.name().matches("nova-[a-z0-9-]{1,50}")
                || !names.add(c.name()) || !STATES.contains(c.status()) || !HEALTH.contains(c.health()))
                throw new IllegalArgumentException();
        }
        for(String name:s.ollama().loadedModels()) {
            if(name==null || name.length()>120) throw new IllegalArgumentException();
        }
    }
    private static boolean validPct(Double v) { return v==null || (Double.isFinite(v) && v>=0 && v<=100); }
    private static boolean validSize(Long used,Long total) {
        return (used==null && total==null) || (used!=null && total!=null && total>0 && used>=0 && used<=total);
    }
    private Overview summarize(Snapshot s,long age) {
        List<Overview.Signal> signals=new ArrayList<>();
        boolean stale=age>staleSeconds;
        if (stale) signals.add(new Overview.Signal("warning","STALE","As métricas estão desatualizadas; não representam o estado atual."));
        if (!s.docker().available()) signals.add(new Overview.Signal("warning","DOCKER_UNKNOWN","Não foi possível consultar o Docker."));
        if (!s.gpu().available()) signals.add(new Overview.Signal("warning","GPU_UNKNOWN","Telemetria NVIDIA não disponível."));
        if (!s.ollama().available()) signals.add(new Overview.Signal("warning","OLLAMA_UNAVAILABLE","Ollama não respondeu ao endpoint local."));
        int running=0, healthy=0, attention=0;
        for (Snapshot.Service c:s.docker().services()) {
            if ("RUNNING".equals(c.status())) running++;
            if ("healthy".equals(c.health())) healthy++;
            if ((c.expected() && !"RUNNING".equals(c.status())) || "unhealthy".equals(c.health())) {
                attention++;
                signals.add(new Overview.Signal("warning","SERVICE_ATTENTION",c.name()+" requer verificação."));
            }
        }
        var h=s.host();
        if (h.cpuPercent()==null || h.memoryTotalBytes()==null || h.diskTotalBytes()==null)
            signals.add(new Overview.Signal("warning","HOST_METRICS_UNKNOWN","Algumas métricas do host não estão disponíveis."));
        if (h.cpuPercent()!=null && h.cpuPercent()>=90)
            signals.add(new Overview.Signal("warning","CPU_HIGH","CPU em 90% ou mais nesta amostra."));
        if (h.memoryUsedBytes()!=null && 100.0*h.memoryUsedBytes()/h.memoryTotalBytes()>=90)
            signals.add(new Overview.Signal("warning","MEMORY_HIGH","Memória em 90% ou mais nesta amostra."));
        if (h.diskUsedBytes()!=null && 100.0*h.diskUsedBytes()/h.diskTotalBytes()>=85)
            signals.add(new Overview.Signal("warning","DISK_HIGH","Disco raiz em 85% ou mais."));
        String state=stale?"STALE":s.mode();
        String health=stale?"UNKNOWN":signals.isEmpty()?"OK":"ATTENTION";
        return new Overview(state,stale?"Última amostra desatualizada.":s.mode().equals("DEMO")?"Amostra simulada para demonstração.":"Amostra coletada no servidor.",
            age,health,s,new Overview.Summary(s.docker().services().size(),running,healthy,attention),List.copyOf(signals));
    }
}
