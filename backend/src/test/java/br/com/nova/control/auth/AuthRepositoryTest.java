package br.com.nova.control.auth;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.UUID;
import static br.com.nova.control.auth.AuthModels.*;
import static org.junit.jupiter.api.Assertions.*;
class AuthRepositoryTest {
    @Test void hashSessionExpiryAndProtection()throws Exception{
        var r=new AuthRepository("jdbc:h2:mem:a_"+UUID.randomUUID().toString().replace("-","")+";DB_CLOSE_DELAY=-1");
        long t=Instant.parse("2026-12-22T20:00:00Z").getEpochSecond();
        r.bootstrap("fixture-hash",t);
        assertTrue(r.hasUsers());
        assertEquals(Role.ADMIN,r.users().get(0).role());
        assertEquals("SELF",r.changeRole("admin","admin",Role.VIEWER,false,t));
        assertTrue(r.create("admin","viewer1","Viewer",Role.VIEWER,"another-fixture-hash",t));
        assertFalse(r.create("admin","viewer1","Viewer",Role.VIEWER,"hash",t));
        String hash=AuthService.tokenHash("fixture-token");
        assertEquals(64,hash.length());
        assertNotNull(r.issueSession("viewer1","another-fixture-hash",hash,t,t+28800));
        assertNotNull(r.identity(hash,t+10));
        assertNull(r.identity(hash,t+1801));
        assertEquals("OK",r.changeRole("admin","viewer1",Role.OPERATOR,true,t+20));
        assertNull(r.identity(hash,t+21));
        assertTrue(r.changePassword("admin","viewer1",null,"reset-hash",true,t+30));
        assertTrue(r.find("viewer1").user().mustChange());
        assertFalse(r.auditEvents().isEmpty());
    }
    @Test void loginThrottleBounded(){
        var th=new LoginThrottle();long t=1000;
        for(int i=0;i<8;i++)assertTrue(th.allow("admin",t));
        assertFalse(th.allow("admin",t));assertTrue(th.allow("admin",t+300));
        assertTrue(AuthService.validPassword("fixture-long-password"));assertFalse(AuthService.validPassword("short"));
    }
}
