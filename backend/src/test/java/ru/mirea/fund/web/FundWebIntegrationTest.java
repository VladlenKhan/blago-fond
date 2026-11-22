package ru.mirea.fund.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:fund;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.jwt.secret-base64=VGhpcy1rZXktaXMtZm9yLWxvY2FsLXRlc3RzLW9ubHktMTIz",
        "app.bootstrap.password=FundTestPassword1!"
})
@AutoConfigureMockMvc
class FundWebIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void contextAndDonationWorkflow() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/api/donations")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.correlationId").exists());

        JsonNode login = login("admin@example.org", "FundTestPassword1!");
        String initial = bearer(login);
        mvc.perform(get("/api/donations").header("Authorization", initial)).andExpect(status().isForbidden());
        JsonNode tokens = changePassword(initial, "FundTestPassword1!", "ChangedPassword42!");
        String admin = bearer(tokens);
        String firstRefresh = tokens.path("refreshToken").asText();

        JsonNode rotated = json(mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.createObjectNode().put("refreshToken", firstRefresh).toString()))
                .andExpect(status().isOk()).andReturn());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.createObjectNode().put("refreshToken", firstRefresh).toString()))
                .andExpect(status().isUnauthorized());

        String requestId = UUID.randomUUID().toString();
        int donorId = json(mvc.perform(post("/api/donors").header("Authorization", admin)
                        .header("X-Correlation-ID", requestId)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"fullName":"Анна Тестова","email":"donor@example.org","phone":"+79991234567","city":"Москва","active":true}
                                """)).andExpect(status().isCreated()).andExpect(header().string("X-Correlation-ID", requestId))
                .andReturn()).path("id").asInt();

        var data = mapper.createObjectNode().put("donorId", donorId).put("purpose", "Лечение 100%")
                .put("amount", 25000).put("category", "MEDICINE").put("status", "NEW").put("recurring", true);
        data.putArray("tags").add("лечение");
        String id = json(mvc.perform(post("/api/donations").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.createObjectNode().put("code", "DON-TEST").set("data", data).toString()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.priority").value("MEDIUM")).andReturn())
                .path("id").asText();

        mvc.perform(get("/api/donations").header("Authorization", admin).param("q", "ЛЕЧЕНИЕ 100%")
                        .param("donorId", String.valueOf(donorId)).param("priority", "MEDIUM").param("recurring", "true")
                        .param("tag", "лечение").param("amount", "25000").param("amountOp", "GTE").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(id));
        mvc.perform(get("/api/donations").header("Authorization", admin).param("q", "%не найдено"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/donations").header("Authorization", admin).param("size", "101"))
                .andExpect(status().isBadRequest());

        data.put("status", "CONFIRMED");
        String update = mapper.createObjectNode().put("version", 0).set("data", data).toString();
        mvc.perform(put("/api/donations/" + id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        mvc.perform(put("/api/donations/" + id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/donations/" + id + "/notes").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"body":"Платеж подтвержден","pinned":true}
                                """)).andExpect(status().isCreated()).andExpect(jsonPath("$.authorId").exists());

        String bulk = """
                {"ids":["%s","%s"],"operation":"ADD_TAG","tag":"проверено"}
                """.formatted(id, UUID.randomUUID());
        mvc.perform(post("/api/donations/bulk").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(bulk))
                .andExpect(status().isOk()).andExpect(jsonPath("$.succeeded[0]").value(id))
                .andExpect(jsonPath("$.errors[0].status").value(404));

        mvc.perform(delete("/api/donations/" + id).header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(true));
        mvc.perform(post("/api/donations/" + id + "/restore").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(false));

        String csv = """
                code,donorId,purpose,category,status,amount,recurring,tags
                IMPORT-1,%d,Сбор средств,ANIMALS,NEW,259.50,false,помощь
                """.formatted(donorId);
        String previewId = preview(admin, csv, "INSERT_ONLY").path("previewId").asText();
        mvc.perform(post("/api/donations/import/apply").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"previewId\":\"" + previewId + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.inserted").value(1));
        assertThat(preview(admin, csv, "INSERT_ONLY").path("invalidRows").asInt()).isEqualTo(1);
        String upsertId = preview(admin, csv.replace("259.50", "300.00"), "UPSERT").path("previewId").asText();
        mvc.perform(post("/api/donations/import/apply").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"previewId\":\"" + upsertId + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.updated").value(1));
        String csvResult = mvc.perform(get("/api/donations/export").header("Authorization", admin).param("q", "IMPORT"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csvResult).contains("IMPORT-1").doesNotContain("DON-TEST");

        mvc.perform(get("/api/analytics/summary").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2));
        mvc.perform(get("/api/admin/audit").header("Authorization", admin).param("eventType", "DONOR_CREATED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].correlationId").value(requestId));

        JsonNode viewer = json(mvc.perform(post("/api/admin/users").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"Наблюдатель","email":"viewer@example.org","roles":["VIEWER"],"active":true}
                                """)).andExpect(status().isCreated()).andReturn());
        String temp = viewer.path("temporaryPassword").asText();
        String viewToken = bearer(changePassword(bearer(login("viewer@example.org", temp)), temp, "ViewerPassword1!"));
        mvc.perform(get("/api/donations").header("Authorization", viewToken)).andExpect(status().isOk());
        mvc.perform(delete("/api/donations/" + id).header("Authorization", viewToken)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/audit").header("Authorization", viewToken)).andExpect(status().isForbidden());

        mvc.perform(post("/api/auth/logout").header("Authorization", bearer(rotated)).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.createObjectNode().put("refreshToken", rotated.path("refreshToken").asText()).toString()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization", admin)).andExpect(status().isUnauthorized());
    }

    private JsonNode preview(String bearer, String csv, String mode) throws Exception {
        var file = new MockMultipartFile("file", "donations.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        return json(mvc.perform(multipart("/api/donations/import/preview").file(file).param("mode", mode)
                .header("Authorization", bearer)).andExpect(status().isOk()).andReturn());
    }

    private JsonNode login(String email, String password) throws Exception {
        return json(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.createObjectNode().put("email", email).put("password", password).toString()))
                .andExpect(status().isOk()).andReturn());
    }

    private JsonNode changePassword(String bearer, String before, String next) throws Exception {
        return json(mvc.perform(post("/api/auth/password").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.createObjectNode().put("currentPassword", before).put("newPassword", next).toString()))
                .andExpect(status().isOk()).andReturn());
    }

    private JsonNode json(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private String bearer(JsonNode result) {
        return "Bearer " + result.path("accessToken").asText();
    }
}
