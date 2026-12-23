package br.com.nova.control.auth;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.scheduling.annotation.Scheduled;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.time.Clock;
import java.util.*;
import static br.com.nova.control.auth.AuthModels.*;

@Service
public class AuthService {
    private final AuthRepository repo;
    private final Clock clock;
    private final Path bootstrap;
    private final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder(12);
    private final SecureRandom rng=new SecureRandom();
    private final LoginThrottle throttle=new LoginThrottle();
    private final LoginThrottle passwordThrottle=new LoginThrottle();
    private String dummyHash;

    public AuthService(AuthRepository repo,Clock clock,@Value("${ncc.bootstrap-password-file}") String bootstrap){
        this.repo=repo;this.clock=clock;this.bootstrap=Path.of(bootstrap);
    }
    @PostConstruct
    public void init()throws Exception{
        // Senha fictícia aleatória apenas para manter o custo de verificação de nomes inexistentes.
        dummyHash=encoder.encode(randomToken());
        if(repo.hasUsers())return;
        if(!Files.isRegularFile(bootstrap)||Files.size(bootstrap)>256)
            throw new IllegalStateException("Bootstrap do Control Center ausente.");
        String password=Files.readString(bootstrap,StandardCharsets.UTF_8);
        if(password.endsWith("\n"))password=password.substring(0,password.length()-1);
        if(!validPassword(password))throw new IllegalStateException("Bootstrap do Control Center inválido.");
        repo.bootstrap(encoder.encode(password),now());
    }
    private long now(){return clock.instant().getEpochSecond();}
    static String normalized(String v){return v==null?"":v.strip().toLowerCase(Locale.ROOT);}
    static boolean validName(String v){return v!=null&&v.matches("[a-z0-9][a-z0-9_.-]{2,31}");}
    static boolean validPassword(String v){return v!=null&&v.length()>=12&&v.getBytes(StandardCharsets.UTF_8).length<=72&&!v.contains("\n")&&!v.contains("\r")&&v.indexOf(0)<0;}
    private static boolean loginPassword(String v){return v!=null&&!v.isEmpty()&&v.getBytes(StandardCharsets.UTF_8).length<=72;}
    private static ResponseStatusException error(HttpStatus status,String message){return new ResponseStatusException(status,message);}
    private String randomToken(){byte[] b=new byte[32];rng.nextBytes(b);return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    static String tokenHash(String value){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII)));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public synchronized LoginResult login(String username,String password)throws SQLException{
        String name=normalized(username),auditName=validName(name)?name:"[invalid]";
        if(!throttle.allow(auditName,now()))throw error(HttpStatus.TOO_MANY_REQUESTS,"Muitas tentativas. Aguarde cinco minutos.");
        Account account=validName(name)?repo.find(name):null;
        boolean match=loginPassword(password)&&encoder.matches(password,account==null?dummyHash:account.passwordHash());
        if(!match||account==null||!account.user().active()){
            repo.audit(now(),auditName,"LOGIN",auditName,"DENIED");
            throw error(HttpStatus.UNAUTHORIZED,"Usuário ou senha inválidos.");
        }
        long ts=now(),expires=ts+8*3600;
        String token=randomToken();
        User user=repo.issueSession(name,account.passwordHash(),tokenHash(token),ts,expires);
        if(user==null)throw error(HttpStatus.UNAUTHORIZED,"Usuário ou senha inválidos.");
        throttle.success(auditName);return new LoginResult(token,user,expires);
    }
    public Identity authenticate(String token)throws SQLException{
        return token!=null&&token.matches("[A-Za-z0-9_-]{43}")?repo.identity(tokenHash(token),now()):null;
    }
    public void logout(Identity identity)throws SQLException{repo.logout(identity,now());}
    public List<User> users()throws SQLException{return repo.users();}
    public List<Audit> audit()throws SQLException{return repo.auditEvents();}
    static Role parseRole(String role){
        try{return Role.valueOf(role==null?"":role);}
        catch(IllegalArgumentException e){throw error(HttpStatus.BAD_REQUEST,"Perfil inválido.");}
    }
    public void create(Identity actor,String username,String displayName,String roleName,String password)throws SQLException{
        String name=normalized(username),display=displayName==null?"":displayName.strip();Role role=parseRole(roleName);
        if(!validName(name)||display.isBlank()||display.length()>80||!validPassword(password))
            throw error(HttpStatus.BAD_REQUEST,"Verifique nome de usuário, nome de exibição e senha de 12 a 72 bytes.");
        if(!repo.create(actor.user().username(),name,display,role,encoder.encode(password),now()))
            throw error(HttpStatus.CONFLICT,"Usuário já existe.");
    }
    public void update(Identity actor,String name,String roleName,Boolean active)throws SQLException{
        if(!validName(name)||active==null)throw error(HttpStatus.BAD_REQUEST,"Dados inválidos.");
        String result=repo.changeRole(actor.user().username(),name,parseRole(roleName),active,now());
        if("MISSING".equals(result))throw error(HttpStatus.NOT_FOUND,"Usuário não encontrado.");
        if(!"OK".equals(result))throw error(HttpStatus.CONFLICT,"A própria conta ou o último administrador não podem ser desativados ou rebaixados.");
    }
    public void reset(Identity actor,String name,String password)throws SQLException{
        if(!validName(name)||!validPassword(password))throw error(HttpStatus.BAD_REQUEST,"Senha inválida.");
        if(name.equals(actor.user().username()))throw error(HttpStatus.CONFLICT,"Use a troca da própria senha.");
        if(!repo.changePassword(actor.user().username(),name,null,encoder.encode(password),true,now()))
            throw error(HttpStatus.NOT_FOUND,"Usuário não encontrado.");
    }
    public void changeOwn(Identity actor,String current,String next)throws SQLException{
        String name=actor.user().username();
        if(!passwordThrottle.allow(name,now()))throw error(HttpStatus.TOO_MANY_REQUESTS,"Muitas tentativas. Aguarde cinco minutos.");
        Account a=repo.find(name);
        if(!validPassword(next)||next.equals(current))throw error(HttpStatus.BAD_REQUEST,"Use uma senha nova com pelo menos 12 caracteres e até 72 bytes.");
        if(a==null||!loginPassword(current)||!encoder.matches(current,a.passwordHash())){
            repo.audit(now(),name,"PASSWORD_CHANGE",name,"DENIED");throw error(HttpStatus.UNAUTHORIZED,"Senha atual inválida.");
        }
        if(!repo.changePassword(name,name,a.passwordHash(),encoder.encode(next),false,now()))
            throw error(HttpStatus.CONFLICT,"Conta alterada; entre novamente.");
        passwordThrottle.success(name);
    }
    @Scheduled(fixedDelay=3600000,initialDelay=30000)
    public void cleanup(){try{repo.cleanup(clock.instant());}catch(SQLException e){/* falha não expõe detalhes/segredos; validade ainda é verificada na consulta */}}
}
