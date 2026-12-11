package com.emsi.certgen;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.emsi.certgen.service.BrevoClient;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Vérifie le schéma et les requêtes avec une base H2 en mode PostgreSQL
 * (la production utilise Aiven PostgreSQL, le développement local MySQL/XAMPP).
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:certgen_pg;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect"
})
@AutoConfigureMockMvc
class PostgresModeTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean BrevoClient mailClient;

    @Test
    void schemaAndQueriesWorkInPostgresMode() throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"youssef.assid\",\"password\":\"Initial123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = json.readTree(body).get("token").asText();

        mvc.perform(post("/api/admin/exports/record").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"exportType\":\"PDF_SEPARES\",\"templateName\":\"modele.pdf\",\"fontName\":\"Lora\","
                                + "\"students\":[{\"nom\":\"Tazi\",\"prenom\":\"Salma\",\"email\":\"salma@test.local\"},"
                                + "{\"nom\":\"Tazi\",\"prenom\":\"Salma\",\"email\":\"SALMA@test.local\"},"
                                + "{\"nom\":\"Idrissi\",\"prenom\":\"Omar\",\"email\":\"\"}]}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/admin/stats").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCertificates").value(3))
                .andExpect(jsonPath("$.distinctStudents").value(2));

        mvc.perform(get("/api/admin/students").param("q", "SALMA").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.totalElements").value(2));

        mvc.perform(get("/api/admin/exports").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.content[0].certificateCount").value(3));
    }
}
