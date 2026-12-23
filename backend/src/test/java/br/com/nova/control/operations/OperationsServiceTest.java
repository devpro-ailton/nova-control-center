package br.com.nova.control.operations;
import br.com.nova.control.auth.AuthRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;
import java.nio.file.*;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class OperationsServiceTest {
    @TempDir Path dir;
    @Test void onlyConfirmedAllowlistedActionCanQueue() throws Exception {
        Path queue=Files.createDirectory(dir.resolve("queue"));Path status=dir.resolve("status.json");
        Clock clock=Clock.fixed(Instant.ofEpochSecond(1000),ZoneOffset.UTC);
        var service=new OperationsService(queue.toString(),status.toString(),clock,
            new AuthRepository("jdbc:h2:mem:ops_fixture;DB_CLOSE_DELAY=-1"));
        assertEquals("UNAVAILABLE",service.overview().sourceState());
        assertThrows(ResponseStatusException.class,()->service.submit("admin","nova-postgres","STOP","PARAR nova-postgres"));
        Files.writeString(status,"""
            {"schemaVersion":1,"updatedAt":1000,"services":[{"target":"nova-webui","state":"RUNNING"},{"target":"nova-searxng","state":"EXITED"}],"history":[]}
            """);
        assertEquals("READY",service.overview().sourceState());
        assertThrows(ResponseStatusException.class,()->service.submit("admin","nova-webui","RESTART","wrong"));
        assertThrows(ResponseStatusException.class,()->service.submit("admin","nova-webui","START","INICIAR nova-webui"));
        var job=service.submit("admin","nova-webui","RESTART","REINICIAR nova-webui");
        assertEquals("RESTART",job.action());
        assertTrue(Files.exists(queue.resolve("nova-webui.json")));
        assertThrows(ResponseStatusException.class,()->service.submit("admin","nova-searxng","START","INICIAR nova-searxng"));
        assertFalse(Files.exists(queue.resolve("nova-searxng.json")));
    }
}
