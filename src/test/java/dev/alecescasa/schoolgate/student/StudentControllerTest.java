package dev.alecescasa.schoolgate.student;

import dev.alecescasa.schoolgate.common.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A "slice" test: only the web layer (controller, JSON, validation, error handler) is started.
 * The service is a mock, so no database is needed.
 */
@WebMvcTest(StudentController.class)
class StudentControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    StudentService service;

    @Test
    void anInvalidBodyGets400WithEveryBadField() throws Exception {
        mvc.perform(post("/api/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentNumber": "", "lastName": "", "gradeLevel": "Grade 4", "section": "A"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.errors.schoolId").exists())
                .andExpect(jsonPath("$.errors.studentNumber").exists())
                .andExpect(jsonPath("$.errors.lastName").exists());

        verify(service, never()).create(any());
    }

    @Test
    void anUnknownStudentGets404ProblemDetails() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.get(id)).thenThrow(new NotFoundException("Student not found: " + id));

        mvc.perform(get("/api/students/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Student not found: " + id));
    }

    @Test
    void aMalformedIdGets400() throws Exception {
        mvc.perform(get("/api/students/not-a-uuid"))
                .andExpect(status().isBadRequest());
    }
}
