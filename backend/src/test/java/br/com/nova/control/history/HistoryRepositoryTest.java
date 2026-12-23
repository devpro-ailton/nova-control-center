package br.com.nova.control.history;

import br.com.nova.control.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class HistoryRepositoryTest {
    @TempDir Path dir;
    final Instant now=Instant.parse("2026-12-22T20:00:00Z");
    HistoryRepository repo(){
        return new HistoryRepository("jdbc:h2:mem:ncc_"+UUID.randomUUID().toString().replace("-","")+";DB_CLOSE_DELAY=-1");
    }
    Overview observation(Instant ts,Double cpu,String serviceState,boolean dockerAvailable,
                         String mode,List<Overview.Signal> signals){
        Snapshot s=new Snapshot(1,ts.toString(),mode,
            new Snapshot.Host(cpu,32,32000L,8000L,10000L,4000L,1L,0.5),
            new Snapshot.Gpu(true,List.of(new Snapshot.Device("0","RTX 3070",10.0,4096.0,8192.0,41.0))),
            new Snapshot.Docker(dockerAvailable,List.of(new Snapshot.Service("nova-webui",true,serviceState,
                "RUNNING".equals(serviceState)?"healthy":"unknown",1.0,1.0))),
            new Snapshot.Ollama(true,5,1,List.of("qwen3:8b")));
        return new Overview(mode,"fixture",0L,signals.isEmpty()?"OK":"ATTENTION",s,
                    new Overview.Summary(1,"RUNNING".equals(serviceState)?1:0,0,0),signals);
    }
    final Overview.Signal high=new Overview.Signal("warning","CPU_HIGH","CPU em 90% ou mais nesta amostra.");

    @Test void deduplicatesAndAggregates() throws Exception {
        var r=repo();
        var obs=observation(now.minusSeconds(10),20.0,"RUNNING",true,"LIVE",List.of());
        assertTrue(r.accept(obs,now).inserted());
        assertFalse(r.accept(obs,now).inserted());
        assertEquals(1,r.status().samples());
        var result=r.history(Period.H1,now);
        assertEquals(1,result.sampleCount());
        var real=result.host().stream().filter(p->p.samples()>0).findFirst().orElseThrow();
        assertEquals(20.0,real.cpuPercent().doubleValue());
        assertEquals(25.0,real.memoryPercent().doubleValue());
        assertEquals(40.0,real.diskPercent().doubleValue());
        assertEquals(50.0,result.gpus().get(0).points().stream().filter(p->p.samples()>0).findFirst().orElseThrow().vramPercent().doubleValue());
        assertEquals(100.0,result.services().get(0).runningPercent().doubleValue());
        assertTrue(result.services().get(0).expected());
        assertEquals(1,result.observations().ollamaResponded());
        assertTrue(result.host().stream().anyMatch(p->p.samples()==0&&p.cpuPercent()==null));
    }
    @Test void demoAndUnknownAreNotFabricated()throws Exception{
        var r=repo();
        r.accept(observation(now.minusSeconds(20),20.0,"RUNNING",true,"DEMO",List.of()),now);
        assertEquals(0,r.status().samples());
        r.accept(observation(now.minusSeconds(10),null,"UNKNOWN",false,"LIVE",List.of()),now);
        var a=r.history(Period.H1,now).services().get(0);
        assertEquals(1,a.unknown());assertEquals(0,a.known());assertNull(a.runningPercent());
    }
    @Test void alertsGroupAndDoNotResolveOnMissingCpu()throws Exception{
        var r=repo();
        r.accept(observation(now.minusSeconds(50),95.0,"RUNNING",true,"LIVE",List.of(high)),now);
        r.accept(observation(now.minusSeconds(40),96.0,"RUNNING",true,"LIVE",List.of(high)),now);
        var a=r.history(Period.H1,now).alerts().get(0);
        assertEquals(now.minusSeconds(50).getEpochSecond(),a.firstSeen());
        assertEquals(now.minusSeconds(40).getEpochSecond(),a.lastSeen());
        assertNull(a.resolvedAt());
        r.accept(observation(now.minusSeconds(30),null,"RUNNING",true,"LIVE",List.of()),now);
        assertNull(r.history(Period.H1,now).alerts().get(0).resolvedAt());
        r.accept(observation(now.minusSeconds(20),12.0,"RUNNING",true,"LIVE",List.of()),now);
        assertNotNull(r.history(Period.H1,now).alerts().get(0).resolvedAt());
        r.accept(observation(now.minusSeconds(10),92.0,"RUNNING",true,"LIVE",List.of(high)),now);
        assertEquals(2,r.history(Period.H1,now).alerts().size());
    }
    @Test void staleDoesNotRecordSampleAndRecovers()throws Exception{
        var r=repo();
        r.accept(Overview.unavailable("STALE","Sem atualização."),now.minusSeconds(20));
        r.accept(Overview.unavailable("STALE","Sem atualização."),now.minusSeconds(10));
        assertEquals(0,r.status().samples());
        var alerts=r.history(Period.H1,now).alerts();
        assertEquals(1,alerts.size());assertEquals("COLLECTOR_STALE",alerts.get(0).code());
        r.accept(observation(now,10.0,"RUNNING",true,"LIVE",List.of()),now);
        assertNotNull(r.history(Period.H1,now).alerts().get(0).resolvedAt());
        assertEquals(1,r.status().samples());
    }
    @Test void retentionAndPersistence()throws Exception{
        String url="jdbc:h2:file:"+dir.resolve("history").toAbsolutePath();
        var r=new HistoryRepository(url);
        r.accept(observation(now.minusSeconds(36*86400L),99.0,"RUNNING",true,"LIVE",List.of(high)),now.minusSeconds(36*86400L));
        r.accept(observation(now,10.0,"RUNNING",true,"LIVE",List.of()),now);
        assertEquals(2,new HistoryRepository(url).status().samples());
        r.purge(now);
        var reopened=new HistoryRepository(url);
        assertEquals(1,reopened.status().samples());
        assertEquals(1,reopened.history(Period.D30,now).sampleCount());
        assertTrue(reopened.history(Period.D30,now).host().size()<=242);
        assertThrows(IllegalArgumentException.class,()->Period.parse("any"));
    }
}
