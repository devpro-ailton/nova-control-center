package br.com.nova.control.clients;

import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public final class NovaSnapshotService {
    private static final int MAX_BYTES=2*1024*1024;
    private final Path path;
    private final Clock clock;
    private final JsonMapper json=JsonMapper.builder().build();
    public record Result(String sourceState,Long ageSeconds,NovaSnapshot snapshot){}
    public NovaSnapshotService(@Value("${ncc.nova-snapshot-file}") String path,Clock clock){
        this.path=Path.of(path);this.clock=clock;
    }
    public Result overview(){
        if(!Files.isRegularFile(path))return new Result("UNAVAILABLE",null,null);
        try(var stream=Files.newInputStream(path)){
            byte[] bytes=stream.readNBytes(MAX_BYTES+1);
            if(bytes.length>MAX_BYTES)throw new IllegalArgumentException();
            NovaSnapshot s=json.readValue(bytes,NovaSnapshot.class);
            if(s==null||s.schemaVersion()!=1||s.summary()==null)throw new IllegalArgumentException();
            LocalDate.parse(s.localDay());LocalDate.parse(s.monthStart());
            bounded(s.users(),500);bounded(s.plans(),100);bounded(s.channels(),20);bounded(s.models(),20);
            for(var p:s.plans())bounded(p.permissions(),100);
            long age=Duration.between(Instant.parse(s.collectedAt()),clock.instant()).getSeconds();
            if(age< -10)throw new IllegalArgumentException();
            return new Result(age>240?"STALE":"LIVE",Math.max(0,age),s);
        }catch(Exception e){return new Result("INVALID",null,null);}
    }
    private static void bounded(List<?> list,int size){
        if(list==null||list.size()>size||list.stream().anyMatch(Objects::isNull))throw new IllegalArgumentException();
    }
}
