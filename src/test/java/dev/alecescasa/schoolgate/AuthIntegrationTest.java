package dev.alecescasa.schoolgate;

import com.jayway.jsonpath.JsonPath;
import dev.alecescasa.schoolgate.auth.AppUser;
import dev.alecescasa.schoolgate.auth.AppUserRepository;
import dev.alecescasa.schoolgate.auth.Role;
import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The real login flow: password -> JWT -> calls with "Authorization: Bearer ...". */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthIntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    AppUserRepository users;
    @Autowired
    SchoolRepository schools;
    @Autowired
    PasswordEncoder encoder;

    private School school;
    private String adminName;
    private String guardName;

    @BeforeEach
    void setUp() {
        school = schools.save(new School("Auth School " + UUID.randomUUID(), ZoneId.of("Asia/Manila"),
                LocalTime.of(5, 30), LocalTime.of(11, 30), LocalTime.of(7, 45), 3));
        adminName = "admin-" + UUID.randomUUID();
        guardName = "guard-" + UUID.randomUUID();
        users.save(new AppUser(school, adminName, encoder.encode("correct-horse"), Role.ADMIN));
        users.save(new AppUser(school, guardName, encoder.encode("battery-staple"), Role.GUARD));
    }

    @Test
    void anAdminLogsInAndUsesTheTokenToCallTheApi() throws Exception {
        String body = mvc.perform(post("/api/auth/token").with(httpBasic(adminName, "correct-horse")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");

        mvc.perform(get("/api/students").param("schoolId", school.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void aWrongPasswordGetsNoToken() throws Exception {
        mvc.perform(post("/api/auth/token").with(httpBasic(adminName, "wrong")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void noTokenMeans401() throws Exception {
        mvc.perform(get("/api/students").param("schoolId", school.getId().toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aForgedTokenMeans401() throws Exception {
        mvc.perform(get("/api/students").param("schoolId", school.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ4In0.bad"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aGuardCanCheckInButCannotManageStudents() throws Exception {
        String body = mvc.perform(post("/api/auth/token").with(httpBasic(guardName, "battery-staple")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String bearer = "Bearer " + JsonPath.<String>read(body, "$.accessToken");

        // Allowed in, then rejected by validation (400), which proves the role rule passed.
        mvc.perform(post("/api/check-ins").header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/students").param("schoolId", school.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isForbidden());
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
