package com.ckdcare;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end API checks against a real PostgreSQL + pgvector database (Testcontainers):
 * account approval, role separation, patient/visit validation, the protocol review and the
 * prescription approval workflow. Tests share one database and run in order.
 */
@SpringBootTest(properties = {
        "ckd.admin.username=itadmin",
        "ckd.admin.password=Admin@12345",
        "ckd.demo.enabled=false",
        "ckd.assistant.ingest-on-startup=false",
})
@AutoConfigureMockMvc
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CkdCareApiIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"));

    @Autowired
    MockMvc mvc;

    static Long patientA;
    static Long patientB;
    static Long reviewVisit;
    static Long prescriptionId;

    // ---------- helpers ----------

    private MockHttpSession login(String username, String password) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    private ResultActions postJson(MockHttpSession s, String url, String body) throws Exception {
        return mvc.perform(post(url).session(s).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions putJson(MockHttpSession s, String url, String body) throws Exception {
        return mvc.perform(put(url).session(s).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static Long id(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private static String visit(String date, int pth, double ca, double p, int lar) {
        return """
                {"visitDate":"%1$s","pth":%2$d,"pthMeasuredOn":"%1$s","calcium":%3$s,"albumin":4.0,"phosphate":%4$s,
                 "chemistryMeasuredOn":"%1$s","larScore":%5$d,"larMeasuredOn":"%1$s","echoResult":"NEGATIVE","echoMeasuredOn":"%1$s"}
                """.formatted(date, pth, ca, p, lar);
    }

    private void signupAndApprove(MockHttpSession admin, String username, String role) throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"Passw0rd!\",\"fullName\":\"Dr %s\",\"requestedRole\":\"%s\"}"
                                .formatted(username, username, role)))
                .andExpect(status().isCreated());
        String pending = mvc.perform(get("/api/admin/users").param("status", "PENDING").session(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        java.util.List<Number> ids = JsonPath.read(pending, "$[?(@.username == '" + username + "')].id");
        Long uid = ids.getFirst().longValue();
        postJson(admin, "/api/admin/users/" + uid + "/approve", "{\"role\":\"%s\"}".formatted(role))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    // ---------- tests ----------

    @Test
    @Order(1)
    void accountsNeedAdminApproval() throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"waiting\",\"password\":\"Passw0rd!\",\"fullName\":\"Dr Waiting\",\"requestedRole\":\"JUNIOR\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"waiting\",\"password\":\"Passw0rd!\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_PENDING"));

        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sneaky\",\"password\":\"Passw0rd!\",\"fullName\":\"X\",\"requestedRole\":\"ADMIN\"}"))
                .andExpect(status().is4xxClientError());

        MockHttpSession admin = login("itadmin", "Admin@12345");
        signupAndApprove(admin, "junior1", "JUNIOR");
        signupAndApprove(admin, "attending1", "ATTENDING");
    }

    @Test
    @Order(2)
    void rolesAreSeparated() throws Exception {
        MockHttpSession admin = login("itadmin", "Admin@12345");
        MockHttpSession junior = login("junior1", "Passw0rd!");
        mvc.perform(get("/api/patients").session(admin)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").session(junior)).andExpect(status().isForbidden());
        mvc.perform(get("/api/patients")).andExpect(status().isUnauthorized());
        // state-changing request without the CSRF token is refused
        mvc.perform(post("/api/patients").session(junior).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(3)
    void patientRegistrationValidatesAndDetectsDuplicates() throws Exception {
        MockHttpSession junior = login("junior1", "Passw0rd!");
        patientA = id(postJson(junior, "/api/patients", "{\"mrn\":\"IT-001\",\"fullName\":\"Test Patient A\",\"age\":55,\"sex\":\"FEMALE\"}")
                .andExpect(status().isCreated()));
        patientB = id(postJson(junior, "/api/patients", "{\"mrn\":\"IT-002\",\"fullName\":\"Test Patient B\",\"age\":61,\"sex\":\"MALE\"}")
                .andExpect(status().isCreated()));

        postJson(junior, "/api/patients", "{\"mrn\":\"it-001\",\"fullName\":\"Someone\",\"age\":40,\"sex\":\"MALE\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_MRN"))
                .andExpect(jsonPath("$.existingPatientId").value(patientA));

        postJson(junior, "/api/patients", "{\"mrn\":\"\",\"fullName\":\"\",\"age\":200,\"sex\":\"MALE\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.mrn").exists())
                .andExpect(jsonPath("$.errors.age").value("Age must be 120 or less"));
    }

    @Test
    @Order(4)
    void visitsAreValidatedAndReviewedWithTheProtocol() throws Exception {
        MockHttpSession junior = login("junior1", "Passw0rd!");
        postJson(junior, "/api/patients/" + patientB + "/visits", visit("2026-09-20", 520, 9.4, 6.1, 8))
                .andExpect(status().isCreated());
        postJson(junior, "/api/patients/" + patientA + "/visits", visit("2026-09-01", 450, 9.5, 6.0, 8))
                .andExpect(status().isCreated());

        postJson(junior, "/api/patients/" + patientA + "/visits", visit("2026-09-01", 450, 9.5, 6.0, 8))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_VISIT"));
        postJson(junior, "/api/patients/" + patientA + "/visits", visit("2026-09-15", 450, 25, 6.0, 8))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.calcium").exists());

        mvc.perform(get("/api/patients/" + patientA + "/visits/reusable").param("visitDate", "2026-10-01").session(junior))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstVisit").value(false))
                .andExpect(jsonPath("$.reusable.length()").value(4));

        reviewVisit = id(postJson(junior, "/api/patients/" + patientA + "/visits", visit("2026-10-01", 500, 9.5, 6.0, 8))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.group").value(1))
                .andExpect(jsonPath("$.pthSection").value("HIGH")));

        mvc.perform(get("/api/visits/" + reviewVisit + "/review").session(junior))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendation.group").value(1))
                .andExpect(jsonPath("$.recommendation.pthSection").value("HIGH"))
                .andExpect(jsonPath("$.recommendation.sourceSlide").value(18))
                .andExpect(jsonPath("$.recommendation.items.length()").value(greaterThan(0)))
                .andExpect(jsonPath("$.similarCase.patient.id").value(patientB))
                .andExpect(jsonPath("$.previousVisit.visitDate").value("2026-09-01"))
                .andExpect(jsonPath("$.disclaimer").value(containsString("clinician")));
    }

    @Test
    @Order(5)
    void prescriptionNeedsAttendingApprovalAndThenLocks() throws Exception {
        MockHttpSession junior = login("junior1", "Passw0rd!");
        MockHttpSession attending = login("attending1", "Passw0rd!");
        String draft = "{\"items\":[{\"drugId\":1,\"dose\":30,\"frequency\":\"ONCE_DAILY\"}],\"dialysateCalcium\":1.25,\"clinicianNote\":\"start cinacalcet\"}";

        prescriptionId = id(putJson(junior, "/api/visits/" + reviewVisit + "/prescription", draft)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT")));

        postJson(junior, "/api/prescriptions/" + prescriptionId + "/approve", "")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ATTENDING_ONLY"));

        postJson(junior, "/api/prescriptions/" + prescriptionId + "/submit", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
        mvc.perform(get("/api/prescriptions").param("scope", "review").session(attending))
                .andExpect(jsonPath("$[?(@.id == " + prescriptionId + ")]").exists());

        postJson(attending, "/api/prescriptions/" + prescriptionId + "/return", "{\"note\":\"\"}")
                .andExpect(status().isBadRequest());
        postJson(attending, "/api/prescriptions/" + prescriptionId + "/return", "{\"note\":\"Check dialysate\"}")
                .andExpect(jsonPath("$.status").value("RETURNED"));
        putJson(junior, "/api/visits/" + reviewVisit + "/prescription", draft).andExpect(status().isOk());
        postJson(junior, "/api/prescriptions/" + prescriptionId + "/submit", "").andExpect(status().isOk());

        postJson(attending, "/api/prescriptions/" + prescriptionId + "/approve", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approverName").value("Dr attending1"));

        putJson(junior, "/api/visits/" + reviewVisit + "/prescription", draft)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_EDITABLE"));
        putJson(junior, "/api/visits/" + reviewVisit, visit("2026-10-01", 510, 9.5, 6.0, 8))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VISIT_LOCKED"));
    }

    @Test
    @Order(6)
    void assistantNeverReceivesPatientIdentifiers() throws Exception {
        MockHttpSession junior = login("junior1", "Passw0rd!");
        postJson(junior, "/api/assistant/ask", "{\"question\":\"What should I give it-001 for high PTH?\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PATIENT_IDENTIFIER"));
        postJson(junior, "/api/assistant/ask", "{\"question\":\"Is Test Patient B on the right binder?\"}")
                .andExpect(jsonPath("$.code").value("PATIENT_IDENTIFIER"));
        // a normal question that repeats words passes the guard (no key in tests, so the assistant reports not configured)
        postJson(junior, "/api/assistant/ask", "{\"question\":\"What is the PTH target and what is the calcium target?\"}")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ASSISTANT_NOT_CONFIGURED"));
    }

    @Test
    @Order(7)
    void adminArchivesWithoutClinicalAccess() throws Exception {
        MockHttpSession admin = login("itadmin", "Admin@12345");
        MockHttpSession junior = login("junior1", "Passw0rd!");
        postJson(admin, "/api/admin/patients/" + patientB + "/archive", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true));
        mvc.perform(get("/api/patients/" + patientB).session(junior)).andExpect(status().isNotFound());
        postJson(admin, "/api/admin/patients/" + patientB + "/restore", "").andExpect(jsonPath("$.archived").value(false));
    }
}
