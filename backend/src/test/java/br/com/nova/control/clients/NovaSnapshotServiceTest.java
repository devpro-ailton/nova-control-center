package br.com.nova.control.clients;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class NovaSnapshotServiceTest {
    @TempDir Path directory;
    final Clock clock=Clock.fixed(Instant.parse("2026-12-22T20:00:00Z"),ZoneOffset.UTC);
    final String sample="""
      {"schemaVersion":1,"collectedAt":"2026-12-22T19:59:30Z","localDay":"2026-12-22","monthStart":"2026-12-01",
       "summary":{"userCount":0,"planCount":0,"activePlanCount":0,"monthRecords":0,"monthRequests":0,
       "monthSuccessRecords":0,"todayRequests":0,"betaAcceptedToday":0,"inputTokens":null,"outputTokens":null,"completeTokenRecords":0},
       "users":[],"plans":[],"channels":[],"models":[]}
      """;
    @Test void unavailableLiveStaleAndInvalid() throws Exception {
        Path file=directory.resolve("snapshot.json");
        var service=new NovaSnapshotService(file.toString(),clock);
        assertEquals("UNAVAILABLE",service.overview().sourceState());
        Files.writeString(file,sample);
        assertEquals("LIVE",service.overview().sourceState());
        assertEquals(30L,service.overview().ageSeconds());
        assertNull(service.overview().snapshot().summary().inputTokens());
        Files.writeString(file,sample.replace("19:59:30","19:50:00"));
        assertEquals("STALE",service.overview().sourceState());
        Files.writeString(file,sample.replace("19:59:30","20:01:00"));
        assertEquals("INVALID",service.overview().sourceState());
        Files.writeString(file,"{}");
        assertEquals("INVALID",service.overview().sourceState());
    }
}
