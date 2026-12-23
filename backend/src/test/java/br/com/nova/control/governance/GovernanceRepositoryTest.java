package br.com.nova.control.governance;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static br.com.nova.control.governance.GovernanceModels.*;

class GovernanceRepositoryTest {
    @Test void lifecycleDedupAcknowledgementRecoveryAndSettings()throws Exception{
        var repo=new GovernanceRepository("jdbc:h2:mem:gov_"+UUID.randomUUID().toString().replace("-","")+";DB_CLOSE_DELAY=-1");
        var s=repo.settings();assertEquals(Thresholds.defaults(),s.thresholds());
        var trigger=new Observation("CPU","WARNING","CPU elevada",true,100);
        repo.evaluate(List.of(trigger),100,1);repo.evaluate(List.of(trigger),110,1);
        assertEquals(1,repo.incidents().size());assertEquals(1,repo.count(false));
        long id=repo.incidents().get(0).id();
        assertTrue(repo.acknowledge(id,111,"admin"));assertFalse(repo.acknowledge(id,112,"admin"));
        assertEquals(1,repo.count(true));assertEquals("ACKNOWLEDGED",repo.incidents().get(0).state());
        repo.evaluate(List.of(),120,1);assertEquals(1,repo.count(true));
        repo.evaluate(List.of(new Observation("CPU","WARNING","CPU normal",false,90)),121,1);
        assertEquals(1,repo.count(true)); // Older sample cannot resolve.
        repo.evaluate(List.of(new Observation("CPU","WARNING","CPU normal",false,130)),130,1);
        assertEquals("RESOLVED",repo.incidents().get(0).state());assertEquals(0,repo.count(true));
        repo.evaluate(List.of(new Observation("CPU","WARNING","CPU elevada",true,140)),140,1);
        assertEquals(2,repo.incidents().size());assertEquals(1,repo.count(false));
        var next=new Thresholds(95,90,85,80,90,80,80);
        assertTrue(repo.update(next,1,150,"admin"));assertFalse(repo.update(next,1,151,"admin"));
        assertEquals(2,repo.settings().revision());
        repo.evaluate(List.of(new Observation("CPU","WARNING","old revision",false,160)),160,1);
        assertEquals(1,repo.count(false)); // stale settings revision not applied.
        repo.addFollowup("CLIENT","12345678-1234","beta","2026-12-22T20:00:00Z","Fixture","admin",170);
        assertEquals("Fixture",repo.followups().get(0).note());
    }
}
