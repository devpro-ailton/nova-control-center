package br.com.nova.control.clients;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;

@RestController
public final class NovaOverviewController {
    private final NovaSnapshotService service;
    public NovaOverviewController(NovaSnapshotService service){this.service=service;}
    @GetMapping("/api/v3/nova/overview")
    public ResponseEntity<NovaSnapshotService.Result> overview(){
        var r=service.overview();
        return ResponseEntity.status(r.snapshot()==null?503:200).cacheControl(CacheControl.noStore()).body(r);
    }
}
