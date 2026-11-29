package dev.alecescasa.schoolgate.student.importer;

import dev.alecescasa.schoolgate.audit.Audited;
import dev.alecescasa.schoolgate.common.NotFoundException;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.item.file.FlatFileParseException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

/**
 * Runs the import job for an uploaded file. Not @Transactional on purpose: the job manages its own
 * transactions, one per chunk.
 */
@Service
public class StudentImportService {

    private static final Logger log = LoggerFactory.getLogger(StudentImportService.class);

    private final JobOperator jobOperator;
    private final Job studentImportJob;
    private final SchoolRepository schools;

    public StudentImportService(JobOperator jobOperator, Job studentImportJob, SchoolRepository schools) {
        this.jobOperator = jobOperator;
        this.studentImportJob = studentImportJob;
        this.schools = schools;
    }

    @Audited(action = "IMPORT", entity = "student")
    public ImportResult importCsv(UUID schoolId, MultipartFile upload) {
        if (!schools.existsById(schoolId)) {
            throw new NotFoundException("School not found: " + schoolId);
        }

        Path file = saveToTempFile(upload);
        try {
            JobParameters parameters = new JobParametersBuilder()
                    .addString(StudentImportJobConfig.PARAM_SCHOOL, schoolId.toString())
                    .addString(StudentImportJobConfig.PARAM_FILE, file.toString())
                    .addLong("startedAt", System.currentTimeMillis()) // makes every run a new job instance
                    .toJobParameters();
            return toResult(jobOperator.start(studentImportJob, parameters));
        } catch (Exception e) {
            throw new IllegalStateException("Could not run the import job", e);
        } finally {
            deleteQuietly(file);
        }
    }

    @SuppressWarnings("unchecked")
    private static ImportResult toResult(JobExecution execution) {
        StepExecution step = execution.getStepExecutions().iterator().next();
        Object notes = step.getExecutionContext().get(StudentRowProcessor.SKIPPED_KEY);
        String error = execution.getAllFailureExceptions().stream()
                .map(StudentImportService::rootMessage)
                .findFirst()
                .orElse(null);
        return new ImportResult(execution.getId(), execution.getStatus().name(), step.getReadCount(),
                step.getWriteCount(), step.getFilterCount(),
                notes instanceof List<?> list ? (List<String>) list : List.of(), error);
    }

    /**
     * A safe message for the caller. The parser's own message includes the server's temp-file path,
     * so it is rebuilt from the line number instead; anything else gets a generic message.
     */
    private static String rootMessage(Throwable t) {
        for (Throwable cause = t; cause != null; cause = cause.getCause()) {
            if (cause instanceof FlatFileParseException parse) {
                String why = parse.getCause() != null ? ": " + parse.getCause().getMessage() : "";
                return "Line " + parse.getLineNumber() + " could not be read" + why;
            }
        }
        log.error("Student import failed", t);
        return "The import stopped unexpectedly.";
    }

    private static Path saveToTempFile(MultipartFile upload) {
        try (InputStream in = upload.getInputStream()) {
            Path file = Files.createTempFile("student-import-", ".csv");
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the uploaded file", e);
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // A leftover temp file is harmless; the OS cleans its temp folder.
        }
    }
}
