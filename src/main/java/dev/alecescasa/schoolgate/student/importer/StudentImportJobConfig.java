package dev.alecescasa.schoolgate.student.importer;

import dev.alecescasa.schoolgate.school.SchoolRepository;
import dev.alecescasa.schoolgate.student.QrTokenGenerator;
import dev.alecescasa.schoolgate.student.Student;
import dev.alecescasa.schoolgate.student.StudentRepository;
import jakarta.validation.Validator;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.UUID;

/**
 * The student import job: one chunk-oriented step.
 * <pre>
 *   FlatFileItemReader (CSV line -> StudentCsvRow)
 *     -> StudentRowProcessor (validate, normalize, filter duplicates -> Student)
 *     -> writer (save 100 students per transaction)
 * </pre>
 * Each chunk of 100 commits on its own: a failure halfway through a large file keeps the chunks
 * already written, and Spring Batch's metadata tables record exactly how far it got.
 */
@Configuration
public class StudentImportJobConfig {

    public static final String JOB_NAME = "studentImportJob";
    public static final String PARAM_FILE = "file";
    public static final String PARAM_SCHOOL = "schoolId";
    static final int CHUNK_SIZE = 100;

    @Bean
    Job studentImportJob(JobRepository jobRepository, Step importStudentsStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(importStudentsStep)
                .build();
    }

    @Bean
    Step importStudentsStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                            FlatFileItemReader<StudentCsvRow> studentCsvReader,
                            StudentRowProcessor studentRowProcessor,
                            ItemWriter<Student> studentWriter) {
        return new StepBuilder("importStudents", jobRepository)
                .<StudentCsvRow, Student>chunk(CHUNK_SIZE)
                .transactionManager(transactionManager)
                .reader(studentCsvReader)
                .processor(studentRowProcessor)
                .writer(studentWriter)
                .build();
    }

    /** @StepScope: built when the step starts, so it can read that run's job parameters. */
    @Bean
    @StepScope
    FlatFileItemReader<StudentCsvRow> studentCsvReader(@Value("#{jobParameters['" + PARAM_FILE + "']}") String file) {
        return new FlatFileItemReaderBuilder<StudentCsvRow>()
                .targetType(StudentCsvRow.class)
                .name("studentCsvReader")
                .resource(new FileSystemResource(file))
                .encoding("UTF-8")
                .linesToSkip(1) // the header line
                .delimited(spec -> spec.names(StudentCsvRow.COLUMNS))
                .build();
    }

    @Bean
    @StepScope
    StudentRowProcessor studentRowProcessor(@Value("#{jobParameters['" + PARAM_SCHOOL + "']}") String schoolId,
                                            SchoolRepository schools, StudentRepository students,
                                            QrTokenGenerator tokens, Validator validator) {
        return new StudentRowProcessor(schools.getReferenceById(UUID.fromString(schoolId)), students, tokens, validator);
    }

    @Bean
    ItemWriter<Student> studentWriter(StudentRepository students) {
        return chunk -> students.saveAll(chunk.getItems());
    }
}
