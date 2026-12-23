package br.com.nova.control.auth;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityIntegrationTest {
    // Credenciais exclusivamente de teste; jamais utilizadas no instalador.
    static final String ADMIN="fixture-admin-3.1-password",TEMP="fixture-temp-3.1-password",NEW="fixture-new-3.1-password";
    static final Path BOOT=fixture();
    static Path fixture(){
        try{Path dir=Files.createTempDirectory("ncc-auth-test-");return Files.writeString(dir.resolve("bootstrap"),ADMIN+"\n");}
        catch(Exception ex){throw new ExceptionInInitializerError(ex);}
    }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry){
        registry.add("ncc.governance-db-url",()->"jdbc:h2:mem:ncc_security_governance;DB_CLOSE_DELAY=-1");
        registry.add("ncc.auth-db-url",()->"jdbc:h2:mem:ncc_security_test;DB_CLOSE_DELAY=-1");
        registry.add("ncc.history-db-url",()->"jdbc:h2:mem:ncc_security_history;DB_CLOSE_DELAY=-1");
        registry.add("ncc.bootstrap-password-file",()->BOOT.toString());
        registry.add("ncc.ops-queue",()->BOOT.resolveSibling("absent-ops-queue").toString());
        registry.add("ncc.ops-status",()->BOOT.resolveSibling("absent-ops-status").toString());
        registry.add("ncc.nova-snapshot-file",()->BOOT.resolveSibling("absent-nova-snapshot").toString());
        registry.add("ncc.metrics-file",()->BOOT.resolveSibling("absent-snapshot").toString());
    }
    @AfterAll static void clean()throws Exception{Files.deleteIfExists(BOOT);Files.deleteIfExists(BOOT.getParent());}
    @LocalServerPort int port;
    final HttpClient http=HttpClient.newHttpClient();
    final JsonMapper json=JsonMapper.builder().build();
    HttpResponse<String> request(String method,String path,String token,Map<String,?> content)throws Exception{
        var b=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path));
        if(token!=null)b.header("Authorization","Bearer "+token);
        if(content==null)b.method(method,HttpRequest.BodyPublishers.noBody());
        else b.header("Content-Type","application/json").method(method,HttpRequest.BodyPublishers.ofString(json.writeValueAsString(content)));
        return http.send(b.build(),HttpResponse.BodyHandlers.ofString());
    }
    String login(String user,String pass)throws Exception{
        var r=request("POST","/api/v3/auth/login",null,Map.of("username",user,"password",pass));
        assertEquals(200,r.statusCode(),r.body());return json.readTree(r.body()).get("token").asText();
    }
    @Test void bearerRbacTemporaryPasswordAndRevocation()throws Exception{
        assertEquals(200,request("GET","/actuator/health",null,null).statusCode());
        assertEquals(401,request("GET","/api/v1/overview",null,null).statusCode());
        assertEquals(401,request("GET","/api/v3/nova/overview",null,null).statusCode());
        assertEquals(401,request("GET","/api/v2/history/status",null,null).statusCode());
        assertEquals(401,request("POST","/api/v3/auth/login",null,Map.of("username","admin","password","wrong-fixture")).statusCode());
        assertEquals(401,request("GET","/api/v4/operations",null,null).statusCode());
        assertEquals(401,request("POST","/api/v4/operations",null,Map.of()).statusCode());
        assertEquals(401,request("GET","/api/v5/governance",null,null).statusCode());
        assertEquals(401,request("PUT","/api/v5/governance/settings",null,Map.of()).statusCode());
        String admin=login("admin",ADMIN);
        assertEquals(200,request("GET","/api/v5/governance",admin,null).statusCode());
        assertEquals(400,request("PUT","/api/v5/governance/settings",admin,Map.of("revision",1,"thresholds",Map.of("cpu",0))).statusCode());
        assertEquals(503,request("POST","/api/v5/governance/followups",admin,Map.of("subjectType","PLAN","reference","beta","snapshotAt","2026-12-22T20:00:00Z","note","Fixture")).statusCode());
        assertEquals(200,request("GET","/api/v4/operations",admin,null).statusCode());
        assertEquals(400,request("POST","/api/v4/operations",admin,Map.of("target","nova-postgres","action","STOP","confirmation","PARAR nova-postgres")).statusCode());
        assertEquals(503,request("POST","/api/v4/operations",admin,Map.of("target","nova-webui","action","RESTART","confirmation","REINICIAR nova-webui")).statusCode());
        assertEquals(503,request("GET","/api/v3/nova/overview",admin,null).statusCode());
        assertEquals(200,request("GET","/api/v3/accounts",admin,null).statusCode());
        assertEquals(200,request("GET","/api/v3/audit",admin,null).statusCode());
        assertEquals(409,request("PUT","/api/v3/accounts/admin",admin,Map.of("role","VIEWER","active",false)).statusCode());
        assertEquals(201,request("POST","/api/v3/accounts",admin,Map.of("username","viewer1","displayName","Viewer fixture","role","VIEWER","password",TEMP)).statusCode());
        assertEquals(201,request("POST","/api/v3/accounts",admin,Map.of("username","operator1","displayName","Operator fixture","role","OPERATOR","password",TEMP)).statusCode());
        String temporary=login("viewer1",TEMP);
        assertEquals(403,request("GET","/api/v2/history/status",temporary,null).statusCode());
        assertEquals(204,request("POST","/api/v3/auth/password",temporary,Map.of("currentPassword",TEMP,"password",NEW)).statusCode());
        assertEquals(401,request("GET","/api/v3/auth/me",temporary,null).statusCode());
        String viewer=login("viewer1",NEW);
        assertEquals(403,request("GET","/api/v3/nova/overview",viewer,null).statusCode());
        assertEquals(403,request("GET","/api/v4/operations",viewer,null).statusCode());
        assertEquals(403,request("GET","/api/v5/governance",viewer,null).statusCode());
        assertEquals(403,request("PUT","/api/v5/governance/settings",viewer,Map.of()).statusCode());
        assertEquals(403,request("POST","/api/v5/governance/followups",viewer,Map.of()).statusCode());
        assertEquals(403,request("POST","/api/v4/operations",viewer,Map.of()).statusCode());
        assertEquals(200,request("GET","/api/v2/history/status",viewer,null).statusCode());
        assertEquals(403,request("GET","/api/v3/accounts",viewer,null).statusCode());
        assertEquals(403,request("GET","/api/v3/audit",viewer,null).statusCode());
        String operatorTemp=login("operator1",TEMP);
        assertEquals(204,request("POST","/api/v3/auth/password",operatorTemp,Map.of("currentPassword",TEMP,"password",NEW)).statusCode());
        String operator=login("operator1",NEW);
        assertEquals(403,request("GET","/api/v3/nova/overview",operator,null).statusCode());
        assertEquals(403,request("GET","/api/v4/operations",operator,null).statusCode());
        assertEquals(403,request("GET","/api/v5/governance",operator,null).statusCode());
        assertEquals(403,request("PUT","/api/v5/governance/settings",operator,Map.of()).statusCode());
        assertEquals(403,request("POST","/api/v5/governance/followups",operator,Map.of()).statusCode());
        assertEquals(403,request("POST","/api/v4/operations",operator,Map.of()).statusCode());
        assertEquals(200,request("GET","/api/v3/audit",operator,null).statusCode());
        assertEquals(403,request("GET","/api/v3/accounts",operator,null).statusCode());
        assertEquals(204,request("PUT","/api/v3/accounts/viewer1",admin,Map.of("role","VIEWER","active",false)).statusCode());
        assertEquals(401,request("GET","/api/v3/auth/me",viewer,null).statusCode());
        assertEquals(204,request("POST","/api/v3/auth/logout",admin,null).statusCode());
        assertEquals(401,request("GET","/api/v3/auth/me",admin,null).statusCode());
    }
}
