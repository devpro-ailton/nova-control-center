package br.com.nova.control.history;
import br.com.nova.control.SnapshotService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;

@Component
public class HistoryCollector {
    private static final Logger LOG=LoggerFactory.getLogger(HistoryCollector.class);
    private final SnapshotService snapshots;
    private final HistoryRepository repo;
    private final Clock clock;
    private long lastPurge=Long.MIN_VALUE,lastErrorLog=Long.MIN_VALUE;
    public HistoryCollector(SnapshotService snapshots,HistoryRepository repo,Clock clock){
        this.snapshots=snapshots;this.repo=repo;this.clock=clock;
    }
    @Scheduled(fixedDelayString="${ncc.history-poll-ms:10000}",initialDelay=1000)
    public void poll(){
        Instant now=clock.instant();
        try {
            repo.accept(snapshots.overview(),now);
            if(lastPurge==Long.MIN_VALUE || now.getEpochSecond()-lastPurge>=3600){
                repo.purge(now);lastPurge=now.getEpochSecond();
            }
        }catch(SQLException|RuntimeException e){
            // Não derruba a API V1 e não repete o log a cada dez segundos.
            if(lastErrorLog==Long.MIN_VALUE||now.getEpochSecond()-lastErrorLog>=60){
                LOG.error("Não foi possível persistir o histórico. Verifique o volume e o banco H2 ({}).",e.getClass().getSimpleName());
                lastErrorLog=now.getEpochSecond();
            }
        }
    }
}
