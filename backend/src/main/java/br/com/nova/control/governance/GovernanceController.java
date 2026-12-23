package br.com.nova.control.governance;

import br.com.nova.control.auth.AuthModels.Identity;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import java.sql.SQLException;
import java.util.Map;
import static br.com.nova.control.governance.GovernanceModels.*;

@RestController
@RequestMapping("/api/v5/governance")
public final class GovernanceController {
    private final GovernanceService service;
    public GovernanceController(GovernanceService service){this.service=service;}
    public record Update(Thresholds thresholds,long revision){}
    public record FollowupRequest(String subjectType,String reference,String snapshotAt,String note){}
    private String actor(Authentication a){return ((Identity)a.getPrincipal()).user().username();}
    @GetMapping public ResponseEntity<Overview> overview()throws SQLException{
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.overview());
    }
    @PutMapping("/settings") public ResponseEntity<Void> settings(@RequestBody Update r,Authentication a)throws SQLException{
        service.settings(r.thresholds(),r.revision(),actor(a));return ResponseEntity.noContent().build();
    }
    @PostMapping("/incidents/{id}/ack") public ResponseEntity<Void> ack(@PathVariable long id,Authentication a)throws SQLException{
        service.acknowledge(id,actor(a));return ResponseEntity.noContent().build();
    }
    @PostMapping("/followups") public ResponseEntity<Void> followup(@RequestBody FollowupRequest r,Authentication a)throws SQLException{
        service.followup(r.subjectType(),r.reference(),r.snapshotAt(),r.note(),actor(a));return ResponseEntity.status(201).build();
    }
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,String>> failure(ResponseStatusException e){
        return ResponseEntity.status(e.getStatusCode()).cacheControl(CacheControl.noStore()).body(Map.of("message",e.getReason()==null?"Solicitação inválida.":e.getReason()));
    }
    @ExceptionHandler(SQLException.class) public ResponseEntity<Map<String,String>> sql(){
        return ResponseEntity.status(503).cacheControl(CacheControl.noStore()).body(Map.of("message","Banco local de governança indisponível."));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String,String>> invalid(){
        return ResponseEntity.badRequest()
            .cacheControl(CacheControl.noStore())
            .body(Map.of("message","Dados inválidos."));
    }
}
