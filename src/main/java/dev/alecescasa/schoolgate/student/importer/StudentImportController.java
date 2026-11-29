package dev.alecescasa.schoolgate.student.importer;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/students/import")
public class StudentImportController {

    private final StudentImportService service;

    public StudentImportController(StudentImportService service) {
        this.service = service;
    }

    /** POST /api/students/import?schoolId=... with a multipart "file" (CSV). Admin only. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportResult importStudents(@RequestParam UUID schoolId, @RequestPart("file") MultipartFile file) {
        return service.importCsv(schoolId, file);
    }
}
