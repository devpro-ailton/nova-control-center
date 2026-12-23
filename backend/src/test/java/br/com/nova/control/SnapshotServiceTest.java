package br.com.nova.control;

import java.nio.file.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SnapshotServiceTest {
    @TempDir Path dir;
    final Clock now=Clock.fixed(Instant.parse("2026-12-22T12:00:00Z"),ZoneOffset.UTC);
    SnapshotService service(){return new SnapshotService(dir.resolve("metrics.json").toString(),now,120);}
    void fixture(String time,String mode,String status) throws Exception {
        String json="""
        {"schemaVersion":1,"collectedAt":"%s","mode":"%s",
         "host":{"cpuPercent":95,"logicalCpus":32,"memoryTotalBytes":1024,"memoryUsedBytes":500,
                 "diskTotalBytes":1024,"diskUsedBytes":900,"uptimeSeconds":3600,"load1":2},
         "gpu":{"available":true,"devices":[{"index":"0","name":"RTX 3060","utilizationPercent":35,"memoryUsedMiB":600,"memoryTotalMiB":12288,"temperatureC":60}]},
         "docker":{"available":true,"services":[{"name":"nova-n8n","expected":true,"status":"%s","health":"none","cpuPercent":1,"memoryPercent":2}]},
         "ollama":{"available":true,"installedCount":2,"loadedCount":1,"loadedModels":["qwen3:8b"]}}
        """.formatted(time,mode,status);
        Files.writeString(dir.resolve("metrics.json"),json);
    }
    @Test void unavailable(){assertEquals("UNAVAILABLE",service().overview().sourceState());}
    @Test void invalid() throws Exception {Files.writeString(dir.resolve("metrics.json"),"not json");assertEquals("INVALID",service().overview().sourceState());}
    @Test void freshAndAlert() throws Exception {
        fixture("2026-12-22T11:59:55Z","LIVE","STOPPED");
        var result=service().overview();
        assertEquals("LIVE",result.sourceState());assertEquals(5L,result.ageSeconds());
        assertEquals("ATTENTION",result.health());assertEquals(1,result.summary().attention());
        assertTrue(result.signals().stream().anyMatch(x->x.code().equals("CPU_HIGH")));
        assertTrue(result.signals().stream().anyMatch(x->x.code().equals("DISK_HIGH")));
    }
    @Test void stale() throws Exception {fixture("2026-12-22T11:57:59Z","LIVE","RUNNING");assertEquals("STALE",service().overview().sourceState());assertEquals("UNKNOWN",service().overview().health());}
    @Test void demo() throws Exception {fixture("2026-12-22T11:59:55Z","DEMO","RUNNING");assertEquals("DEMO",service().overview().sourceState());}
    @Test void future() throws Exception {fixture("2026-12-22T12:01:00Z","LIVE","RUNNING");assertEquals("INVALID",service().overview().sourceState());}
    @Test void badState() throws Exception {fixture("2026-12-22T11:59:55Z","LIVE","not-real");assertEquals("INVALID",service().overview().sourceState());}
    @Test void excessiveSize() throws Exception {Files.writeString(dir.resolve("metrics.json"),"x".repeat(256*1024+1));assertEquals("INVALID",service().overview().sourceState());}
}
