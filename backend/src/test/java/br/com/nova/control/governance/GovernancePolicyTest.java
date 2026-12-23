package br.com.nova.control.governance;
import br.com.nova.control.Snapshot;
import br.com.nova.control.Overview;
import br.com.nova.control.clients.*;
import java.math.BigInteger;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static br.com.nova.control.governance.GovernanceModels.*;

class GovernancePolicyTest {
    static final Thresholds T=Thresholds.defaults();
    static final String AT="2026-12-22T20:00:00Z";
    static NovaSnapshot.Client client(String ref,String plan,Boolean active,Integer daily,Long monthly,long beta,BigInteger input,BigInteger output){
        return new NovaSnapshot.Client(ref,"Fixture","active","active",plan,active,daily,monthly,0,beta,0,0,input,output);
    }
    static NovaSnapshotService.Result nova(List<NovaSnapshot.Client> users){
        var s=new NovaSnapshot(1,AT,"2026-12-22","2026-12-01",new NovaSnapshot.Summary(users.size(),0,0,0,0,0,0,0,null,null,0),
            users,List.of(),List.of(),List.of());
        return new NovaSnapshotService.Result("LIVE",5L,s);
    }
    @Test void exactThresholdAndKnownTokens(){
        assertTrue(GovernancePolicy.atThreshold(BigInteger.valueOf(24),30,80));
        assertFalse(GovernancePolicy.atThreshold(BigInteger.valueOf(23),30,80));
        assertFalse(GovernancePolicy.atThreshold(BigInteger.ZERO,0,80));
        assertNull(GovernancePolicy.knownTokens(client("00000000-0000","beta",true,30,100L,0,null,null)));
        assertEquals(BigInteger.valueOf(80),GovernancePolicy.knownTokens(client("00000000-0000","beta",true,30,100L,0,BigInteger.valueOf(80),null)));
    }
    @Test void consumptionBetaOnlyAndAmbiguousReferences(){
        var a=client("12345678-1234","beta",true,30,100L,24,BigInteger.valueOf(80),null);
        var b=client("12345678-1234","private",false,10,100L,9,null,null);
        var report=GovernancePolicy.consumption(nova(List.of(a,b)),T);
        assertEquals(2,report.flaggedCount());
        assertEquals(List.of("BETA_DAILY","MONTHLY_TOKENS"),report.flagged().get(0).reasons());
        assertEquals(List.of("PLAN_INACTIVE"),report.flagged().get(1).reasons());
        assertTrue(report.clientChoices().isEmpty());
        assertEquals("80",report.plans().get(0).observedTokens());
    }
    @Test void staleNotZeroEvidence(){
        var c=GovernancePolicy.consumption(new NovaSnapshotService.Result("STALE",600L,nova(List.of()).snapshot()),T);
        assertEquals("STALE",c.sourceState());assertNull(c.collectedAt());
        var obs=GovernancePolicy.evaluate(Overview.unavailable("UNAVAILABLE","fixture"),
            new NovaSnapshotService.Result("STALE",600L,null),T,1000L);
        assertEquals(2,obs.size());assertTrue(obs.stream().allMatch(Observation::triggered));
    }
    @Test void liveHardwareAndRecovery(){
        var host=new Snapshot.Host(95.0,32,100L,20L,100L,86L,100L,0.1);
        var gpu=new Snapshot.Gpu(true,List.of(new Snapshot.Device("0","Fixture",0.0,91.0,100.0,81.0)));
        var snapshot=new Snapshot(1,AT,"LIVE",host,gpu,new Snapshot.Docker(true,List.of()),new Snapshot.Ollama(true,1,0,List.of()));
        var obs=GovernancePolicy.evaluate(new Overview("LIVE","",0L,"OK",snapshot,null,List.of()),nova(List.of()),T,1000L);
        assertTrue(obs.stream().anyMatch(x->x.code().equals("CPU")&&x.triggered()));
        assertTrue(obs.stream().anyMatch(x->x.code().equals("DISK")&&x.triggered()));
        assertTrue(obs.stream().anyMatch(x->x.code().equals("GPU_TEMP")&&x.triggered()));
        assertTrue(obs.stream().anyMatch(x->x.code().equals("VRAM")&&x.triggered()));
        assertTrue(obs.stream().anyMatch(x->x.code().equals("MEMORY")&&!x.triggered()));
    }
}
