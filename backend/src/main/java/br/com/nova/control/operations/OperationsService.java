package br.com.nova.control.operations;

import br.com.nova.control.auth.AuthRepository;
import java.io.*;
import java.nio.file.*;
import java.time.Clock;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@Service
public final class OperationsService {
    private static final Set<String> TARGETS=Set.of("nova-webui","nova-searxng");
    private static final Map<String,String> WORDS=Map.of("START","INICIAR","STOP","PARAR","RESTART","REINICIAR");
    private static final int MAX_BYTES=256*1024;
    private final Path queue,status;
    private final Clock clock;
    private final AuthRepository audit;
    private final JsonMapper json=JsonMapper.builder().build();
    public record Job(String id,String target,String action,String actor,long createdAt){}
    public record Event(String id,String target,String action,String actor,long createdAt,Long startedAt,Long finishedAt,String outcome,String message){}
    public record Target(String target,String state){}
    public record Snapshot(int schemaVersion,long updatedAt,List<Target> services,List<Event> history){}
    public record Overview(String sourceState,Snapshot snapshot,List<String> pending){}
    public OperationsService(@Value("${ncc.ops-queue}") String queue,@Value("${ncc.ops-status}") String status,Clock clock,AuthRepository audit){
        this.queue=Path.of(queue);this.status=Path.of(status);this.clock=clock;this.audit=audit;
    }
    private static ResponseStatusException error(HttpStatus s,String m){return new ResponseStatusException(s,m);}
    private long now(){return clock.instant().getEpochSecond();}
    public Overview overview(){
        try(var in=Files.newInputStream(status)){
            byte[] raw=in.readNBytes(MAX_BYTES+1);
            if(raw.length>MAX_BYTES)throw new IOException();
            var s=json.readValue(raw,Snapshot.class);
            if(s==null||s.schemaVersion()!=1||s.services()==null||s.history()==null||s.history().size()>100||
               s.services().size()!=TARGETS.size()||!s.services().stream().map(Target::target).collect(java.util.stream.Collectors.toSet()).equals(TARGETS)||
               s.updatedAt()>now()+5)throw new IOException();
            var pending=TARGETS.stream().filter(t->Files.exists(queue.resolve(t+".json"),LinkOption.NOFOLLOW_LINKS)).sorted().toList();
            return new Overview(now()-s.updatedAt()>55?"STALE":"READY",s,pending);
        }catch(Exception e){return new Overview("UNAVAILABLE",null,List.of());}
    }
    public synchronized Job submit(String actor,String target,String action,String confirmation)throws Exception{
        if(target==null||action==null||!TARGETS.contains(target)||!WORDS.containsKey(action)||
           !Objects.equals(confirmation,WORDS.get(action)+" "+target))
            throw error(HttpStatus.BAD_REQUEST,"Alvo, ação ou confirmação inválida.");
        Overview overview=overview();
        if(!overview.sourceState().equals("READY"))throw error(HttpStatus.SERVICE_UNAVAILABLE,"Executor indisponível ou desatualizado.");
        Snapshot s=overview.snapshot();
        if(!overview.pending().isEmpty()||s.history().stream().anyMatch(e->"RUNNING".equals(e.outcome())))
            throw error(HttpStatus.CONFLICT,"Já existe uma operação pendente ou em execução.");
        if(s.history().stream().anyMatch(e->target.equals(e.target())&&e.startedAt()!=null&&now()-e.startedAt()<120))
            throw error(HttpStatus.TOO_MANY_REQUESTS,"Aguarde 120 segundos entre comandos deste serviço.");
        String state=s.services().stream().filter(t->target.equals(t.target())).findFirst().orElseThrow().state();
        if(!allowedState(action,state))throw error(HttpStatus.CONFLICT,"Estado do serviço incompatível com esta ação.");
        var job=new Job(UUID.randomUUID().toString(),target,action,actor,now());
        // Audit before the request becomes visible to the host. REQUESTED does not claim execution.
        audit.audit(now(),actor,"DOCKER_"+action,target,"REQUESTED");
        Path file=queue.resolve(target+".json");
        Path tmp=Files.createTempFile(queue,".pending-",".tmp");
        try{
            Files.write(tmp,json.writeValueAsBytes(job),StandardOpenOption.TRUNCATE_EXISTING);
            if(Files.exists(file,LinkOption.NOFOLLOW_LINKS))throw error(HttpStatus.CONFLICT,"Já existe solicitação pendente.");
            Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE);
            return job;
        }finally{Files.deleteIfExists(tmp);}
    }
    static boolean allowedState(String action,String state){
        return "START".equals(action)?Set.of("EXITED","CREATED").contains(state):
            Set.of("STOP","RESTART").contains(action)&&"RUNNING".equals(state);
    }
}
