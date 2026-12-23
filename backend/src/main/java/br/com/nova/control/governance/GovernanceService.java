package br.com.nova.control.governance;

import br.com.nova.control.SnapshotService;
import br.com.nova.control.clients.NovaSnapshotService;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Clock;
import java.sql.SQLException;
import java.util.*;
import static br.com.nova.control.governance.GovernanceModels.*;

@Service
public final class GovernanceService {
    private final GovernanceRepository repo;
    private final SnapshotService host;
    private final NovaSnapshotService nova;
    private final Clock clock;
    private record Heartbeat(String state,Long time){}
    private volatile Heartbeat heartbeat=new Heartbeat("STARTING",null);
    public GovernanceService(GovernanceRepository repo,SnapshotService host,NovaSnapshotService nova,Clock clock){
        this.repo=repo;this.host=host;this.nova=nova;this.clock=clock;
    }
    private long now(){return clock.instant().getEpochSecond();}
    private static ResponseStatusException error(HttpStatus s,String m){return new ResponseStatusException(s,m);}
    @Scheduled(fixedDelay=30000,initialDelay=2000)
    public synchronized void poll(){
        long now=now();
        try{
            Settings settings=repo.settings();
            repo.evaluate(GovernancePolicy.evaluate(host.overview(),nova.overview(),settings.thresholds(),now),now,settings.revision());
            heartbeat=new Heartbeat("READY",now);
        }catch(SQLException|RuntimeException e){
            heartbeat=new Heartbeat("UNAVAILABLE",heartbeat.time());
        }
    }
    public synchronized Overview overview()throws SQLException{
        Settings s=repo.settings();
        Heartbeat h=heartbeat;
        String state="READY".equals(h.state())&&h.time()!=null&&now()-h.time()>90?"STALE":h.state();
        return new Overview(s,state,h.time(),host.overview().sourceState(),GovernancePolicy.consumption(nova.overview(),s.thresholds()),
            repo.count(false),repo.count(true),repo.incidents(),repo.followups());
    }
    public synchronized void settings(Thresholds t,long revision,String actor)throws SQLException{
        if(t==null||!t.valid()||revision<1)throw error(HttpStatus.BAD_REQUEST,"Use limites de 1 a 100% e temperatura de 30 a 100 °C.");
        if(!repo.update(t,revision,now(),actor))throw error(HttpStatus.CONFLICT,"Configuração alterada. Atualize a página.");
        poll();
    }
    public synchronized void acknowledge(long id,String actor)throws SQLException{
        if(id<1)throw error(HttpStatus.BAD_REQUEST,"Identificador inválido.");
        if(!repo.acknowledge(id,now(),actor))throw error(HttpStatus.CONFLICT,"Alerta inexistente, já reconhecido ou encerrado.");
    }
    public synchronized void followup(String type,String reference,String snapshotAt,String note,String actor)throws SQLException{
        if(!Set.of("CLIENT","PLAN").contains(type==null?"":type)||reference==null||reference.isBlank()||reference.length()>100||
           note==null||note.strip().isBlank()||note.length()>500||snapshotAt==null||snapshotAt.length()>35)
            throw error(HttpStatus.BAD_REQUEST,"Selecione um registro e escreva uma observação de até 500 caracteres.");
        var result=nova.overview();
        if(!"LIVE".equals(result.sourceState())||result.snapshot()==null)
            throw error(HttpStatus.SERVICE_UNAVAILABLE,"Amostra de clientes indisponível.");
        var snapshot=result.snapshot();
        if(!snapshot.collectedAt().equals(snapshotAt))
            throw error(HttpStatus.CONFLICT,"A amostra mudou. Atualize e confirme o registro antes de salvar.");
        String plan=null;
        if("CLIENT".equals(type)){
            if(!reference.matches("[0-9a-f]{8}-[0-9a-f]{4}"))throw error(HttpStatus.BAD_REQUEST,"Referência inválida.");
            var found=snapshot.users().stream().filter(u->reference.equals(u.reference())).toList();
            if(found.size()!=1)throw error(HttpStatus.CONFLICT,"Referência ausente ou ambígua nesta amostra.");
            plan=found.get(0).planCode();
        }else{
            if(snapshot.plans().stream().filter(p->reference.equals(p.code())).count()!=1)
                throw error(HttpStatus.CONFLICT,"Plano ausente ou ambíguo nesta amostra.");
            plan=reference;
        }
        repo.addFollowup(type,reference,plan,snapshotAt,note.strip(),actor,now());
    }
}
