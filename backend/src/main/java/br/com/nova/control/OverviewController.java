package br.com.nova.control;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class OverviewController {
    private final SnapshotService service;
    public OverviewController(SnapshotService service){this.service=service;}
    @GetMapping("/overview")
    public ResponseEntity<Overview> overview() {
        var result=service.overview();
        return ResponseEntity.status(result.metrics()==null?HttpStatus.SERVICE_UNAVAILABLE:HttpStatus.OK)
                .cacheControl(CacheControl.noStore()).body(result);
    }
}
