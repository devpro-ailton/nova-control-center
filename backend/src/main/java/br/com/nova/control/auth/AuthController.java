package br.com.nova.control.auth;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import java.sql.SQLException;
import java.util.*;
import static br.com.nova.control.auth.AuthModels.*;

@RestController
@RequestMapping("/api/v3")
public class AuthController {
    private final AuthService service;
    public AuthController(AuthService service){this.service=service;}
    public record LoginRequest(String username,String password){}
    public record AccountRequest(String username,String displayName,String role,String password){}
    public record UpdateRequest(String role,Boolean active){}
    public record ResetRequest(String password){}
    public record PasswordRequest(String currentPassword,String password){}
    private Identity identity(Authentication a){return (Identity)a.getPrincipal();}
    private <T> ResponseEntity<T> ok(T value){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value);}
    @PostMapping("/auth/login") public ResponseEntity<LoginResult> login(@RequestBody LoginRequest r)throws SQLException{return ok(service.login(r.username(),r.password()));}
    @GetMapping("/auth/me") public ResponseEntity<User> me(Authentication a){return ok(identity(a).user());}
    @PostMapping("/auth/logout") public ResponseEntity<Void> logout(Authentication a)throws SQLException{
        service.logout(identity(a));return ResponseEntity.noContent().build();
    }
    @PostMapping("/auth/password") public ResponseEntity<Void> password(Authentication a,@RequestBody PasswordRequest r)throws SQLException{
        service.changeOwn(identity(a),r.currentPassword(),r.password());return ResponseEntity.noContent().build();
    }
    @GetMapping("/accounts") public ResponseEntity<List<User>> users()throws SQLException{return ok(service.users());}
    @PostMapping("/accounts") public ResponseEntity<Void> create(Authentication a,@RequestBody AccountRequest r)throws SQLException{
        service.create(identity(a),r.username(),r.displayName(),r.role(),r.password());return ResponseEntity.status(201).build();
    }
    @PutMapping("/accounts/{name}") public ResponseEntity<Void> update(Authentication a,@PathVariable String name,@RequestBody UpdateRequest r)throws SQLException{
        service.update(identity(a),name,r.role(),r.active());return ResponseEntity.noContent().build();
    }
    @PostMapping("/accounts/{name}/reset") public ResponseEntity<Void> reset(Authentication a,@PathVariable String name,@RequestBody ResetRequest r)throws SQLException{
        service.reset(identity(a),name,r.password());return ResponseEntity.noContent().build();
    }
    @GetMapping("/audit") public ResponseEntity<List<Audit>> audit()throws SQLException{return ok(service.audit());}
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,String>> status(ResponseStatusException ex){
        return ResponseEntity.status(ex.getStatusCode()).cacheControl(CacheControl.noStore()).body(Map.of("message",Objects.requireNonNullElse(ex.getReason(),"Solicitação inválida.")));
    }
    @ExceptionHandler(SQLException.class) public ResponseEntity<Map<String,String>> sql(){
        return ResponseEntity.status(503).cacheControl(CacheControl.noStore()).body(Map.of("message","Banco de autenticação indisponível."));
    }
    @ExceptionHandler(HttpMessageNotReadableException.class) public ResponseEntity<Map<String,String>> invalid(){
        return ResponseEntity.badRequest().body(Map.of("message","Dados inválidos."));
    }
}
