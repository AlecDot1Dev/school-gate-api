package dev.alecescasa.schoolgate.sis;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class SisSyncController {

    private final SisSyncService service;

    public SisSyncController(SisSyncService service) {
        this.service = service;
    }

    /** POST /api/schools/{schoolId}/sis-sync (admin): pull the student list from the SIS now. */
    @PostMapping("/api/schools/{schoolId}/sis-sync")
    public SyncResult sync(@PathVariable UUID schoolId) {
        return service.sync(schoolId);
    }
}
