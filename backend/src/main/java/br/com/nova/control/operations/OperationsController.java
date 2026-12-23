package br.com.nova.control.operations;

import br.com.nova.control.auth.AuthModels.Identity;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v4/operations")
public final class OperationsController {
    private final OperationsService service;
    public OperationsController(OperationsService service){this.service=service;}
    public record Request(String target,String action,String confirmation){}
    @GetMapping public ResponseEntity<OperationsService.Overview> status(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.overview());
    }
    @PostMapping public ResponseEntity<OperationsService.Job> submit(Authentication a,@RequestBody Request r)throws Exception{
        String actor=((Identity)a.getPrincipal()).user().username();
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(service.submit(actor,r.target(),r.action(),r.confirmation()));
    }
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,String>> failure(ResponseStatusException e){
        return ResponseEntity.status(e.getStatusCode()).cacheControl(CacheControl.noStore()).body(Map.of("message",e.getReason()==null?"Solicitação inválida.":e.getReason()));
    }
    @ExceptionHandler(Exception.class) public ResponseEntity<Map<String,String>> failure(){
        return ResponseEntity.status(503).cacheControl(CacheControl.noStore()).body(Map.of("message","Não foi possível registrar a operação."));
    }
}
