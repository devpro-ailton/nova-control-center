package br.com.nova.control.history;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.time.Clock;
import java.sql.SQLException;
import java.util.Map;

@RestController
@RequestMapping("/api/v2/history")
public class HistoryController {
    private final HistoryRepository repo;
    private final Clock clock;
    public HistoryController(HistoryRepository repo,Clock clock){this.repo=repo;this.clock=clock;}
    @GetMapping
    public ResponseEntity<?> history(@RequestParam(name="period",defaultValue="24h") String key){
        try {
            var result=repo.history(Period.parse(key),clock.instant());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
        }catch(IllegalArgumentException e){return ResponseEntity.badRequest().body(Map.of("message","Período inválido. Use 1h, 24h, 7d ou 30d."));}
        catch(SQLException e){return unavailable();}
    }
    @GetMapping("/status")
    public ResponseEntity<?> status(){
        try{return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(repo.status());}
        catch(SQLException e){return unavailable();}
    }
    private ResponseEntity<?> unavailable(){
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).cacheControl(CacheControl.noStore())
                .body(Map.of("state","UNAVAILABLE","message","Banco de histórico indisponível."));
    }
}
