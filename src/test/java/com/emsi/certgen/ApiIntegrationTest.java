package com.emsi.certgen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.emsi.certgen.service.BrevoClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Parcours complet de l'API sur H2, Brevo simulé. */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean BrevoClient mailClient;

    static String superToken;
    static String adminToken;
    static Long adminId;

    @BeforeEach
    void mockBrevo() {
        when(mailClient.send(any())).thenReturn(new BrevoClient.Result(true, 202, null));
        when(mailClient.isConfigured()).thenReturn(true);
    }

    private JsonNode body(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String login(String identifier, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("identifier", identifier, "password", password))))
                .andExpect(status().isOk()).andReturn();
        return body(r).get("token").asText();
    }

    @Test @Order(1)
    void healthIsPublicAndApiIsProtected() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"));
        mvc.perform(get("/api/health/db")).andExpect(status().isOk())
                .andExpect(jsonPath("$.database").value("UP"));
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").exists());
        mvc.perform(get("/api/admin/exports").header("Authorization", "Bearer faux.jeton.jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test @Order(2)
    void corsPreflightIsAllowed() throws Exception {
        mvc.perform(options("/api/auth/login")
                        .header("Origin", "https://emsi-test.netlify.app")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://emsi-test.netlify.app"));
    }

    @Test @Order(3)
    void superAdminCreatedAtStartupCanLoginWithUsernameOrEmail() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"youssef.assid\",\"password\":\"mauvais1\"}"))
                .andExpect(status().isUnauthorized());

        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"superadmin@test.local\",\"password\":\"Initial123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin.role").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.admin.mustChangePassword").value(true))
                .andExpect(jsonPath("$.expiresAt", endsWith("Z")))
                .andReturn();
        superToken = body(r).get("token").asText();
        assertThat(superToken).isNotBlank();
    }

    @Test @Order(4)
    void changePasswordReturnsNewTokenAndInvalidatesOldOne() throws Exception {
        Thread.sleep(1100); // iat (en secondes) strictement antérieur au changement
        String old = superToken;
        MvcResult r = mvc.perform(put("/api/auth/me/password").header("Authorization", "Bearer " + old)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Initial123\",\"newPassword\":\"Nouveau2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin.mustChangePassword").value(false))
                .andReturn();
        superToken = body(r).get("token").asText();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + old)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + superToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("youssef.assid"))
                .andExpect(jsonPath("$.createdAt", endsWith("Z")));
    }

    @Test @Order(5)
    void superAdminCreatesAdminAndWelcomeEmailIsSent() throws Exception {
        MvcResult r = mvc.perform(post("/api/admins").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sara.admin\",\"fullName\":\"Sara Admin\",\"email\":\"sara@test.local\","
                                + "\"password\":\"Temp12345\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.admin.role").value("ADMIN"))
                .andExpect(jsonPath("$.welcomeEmailSent").value(true))
                .andReturn();
        adminId = body(r).get("admin").get("id").asLong();

        ArgumentCaptor<BrevoClient.Mail> mail = ArgumentCaptor.forClass(BrevoClient.Mail.class);
        verify(mailClient, atLeastOnce()).send(mail.capture());
        BrevoClient.Mail welcome = mail.getValue();
        assertThat(welcome.to()).isEqualTo("sara@test.local");
        assertThat(welcome.html()).contains("https://emsi-test.netlify.app/login");

        // doublon de username
        mvc.perform(post("/api/admins").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"SARA.ADMIN\",\"email\":\"autre@test.local\",\"password\":\"Temp12345\"}"))
                .andExpect(status().isConflict());

        adminToken = login("sara.admin", "Temp12345");
    }

    @Test @Order(13)
    void certificateEmailEndpointsAreGone() throws Exception {
        mvc.perform(get("/api/emails/logs").header("Authorization", "Bearer " + superToken))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/webhook/sendgrid").contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isUnauthorized());
    }

    @Test @Order(6)
    void normalAdminCannotManageAdminsOrSeeDashboard() throws Exception {
        mvc.perform(get("/api/admins").header("Authorization", "Bearer " + adminToken)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/stats").header("Authorization", "Bearer " + adminToken)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/exports").header("Authorization", "Bearer " + adminToken)).andExpect(status().isForbidden());
    }

    @Test @Order(7)
    void adminRecordsExport() throws Exception {
        mvc.perform(post("/api/admin/exports/record").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"exportType\":\"ZIP\",\"templateName\":\"modele.pdf\",\"fontName\":\"Cinzel\","
                                + "\"students\":[{\"nom\":\"Benali\",\"prenom\":\"Mehdi\",\"email\":\"mehdi@test.local\"},"
                                + "{\"nom\":\"Chraïbi\",\"prenom\":\"Inès\",\"email\":\"\"}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.certificateCount").value(2));
    }

    @Test @Order(10)
    void dashboard() throws Exception {
        mvc.perform(get("/api/admin/stats").header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBatches").value(1))
                .andExpect(jsonPath("$.totalCertificates").value(2))
                .andExpect(jsonPath("$.distinctStudents").value(2))
                .andExpect(jsonPath("$.totalAdmins").value(2))
                .andExpect(jsonPath("$.recentExports[0].createdAt", endsWith("Z")));

        mvc.perform(get("/api/admin/students").param("q", "mehdi").header("Authorization", "Bearer " + superToken))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].adminUsername").value("sara.admin"));

        MvcResult csv = mvc.perform(get("/api/admin/students/export.csv").header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        String text = csv.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(text).startsWith("﻿Nom;Prénom;Email");
        assertThat(text).contains("Chraïbi;Inès;");
    }

    @Test @Order(11)
    void forgotAndResetPassword() throws Exception {
        mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"inconnu@test.local\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"sara@test.local\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<BrevoClient.Mail> mail = ArgumentCaptor.forClass(BrevoClient.Mail.class);
        verify(mailClient, atLeastOnce()).send(mail.capture());
        String text = mail.getValue().text();
        Matcher m = Pattern.compile("reset-password\\?token=([A-Za-z0-9_-]+)").matcher(text);
        assertThat(m.find()).isTrue();
        assertThat(text).contains("https://emsi-test.netlify.app/reset-password?token=");

        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + m.group(1) + "\",\"newPassword\":\"court\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + m.group(1) + "\",\"newPassword\":\"Reinit2026\"}"))
                .andExpect(status().isOk());
        // jeton à usage unique
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + m.group(1) + "\",\"newPassword\":\"Reinit2027\"}"))
                .andExpect(status().isBadRequest());
        login("sara@test.local", "Reinit2026");
    }

    @Test @Order(12)
    void superAdminDeletesAdminButHistoryIsKept() throws Exception {
        mvc.perform(delete("/api/admins/" + adminId).header("Authorization", "Bearer " + superToken))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/students").header("Authorization", "Bearer " + superToken))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].adminUsername").value("sara.admin"));
        // le super admin ne peut pas se supprimer
        MvcResult me = mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + superToken)).andReturn();
        long superId = body(me).get("id").asLong();
        mvc.perform(delete("/api/admins/" + superId).header("Authorization", "Bearer " + superToken))
                .andExpect(status().isBadRequest());
    }

    private static String tokenOf(String link) {
        return link.substring(link.indexOf("token=") + 6);
    }

    @Test @Order(14)
    void invitationFlowCreatesAccountWithoutUsername() throws Exception {
        // L'email d'un admin existant ne peut pas être invité
        mvc.perform(post("/api/admins/invitations").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"superadmin@test.local\"}"))
                .andExpect(status().isConflict());

        MvcResult r = mvc.perform(post("/api/admins/invitations").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nadia.alaoui@test.local\",\"fullName\":\"Nadia Alaoui\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.emailSent").value(true))
                .andExpect(jsonPath("$.invitation.expired").value(false))
                .andExpect(jsonPath("$.invitation.expiresAt", endsWith("Z")))
                .andReturn();
        String link = body(r).get("inviteLink").asText();
        assertThat(link).startsWith("https://emsi-test.netlify.app/invitation?token=");
        String token = tokenOf(link);

        ArgumentCaptor<BrevoClient.Mail> mail = ArgumentCaptor.forClass(BrevoClient.Mail.class);
        verify(mailClient, atLeastOnce()).send(mail.capture());
        assertThat(mail.getValue().to()).isEqualTo("nadia.alaoui@test.local");
        assertThat(mail.getValue().html()).contains(link).contains("Créer mon compte");

        mvc.perform(get("/api/admins/invitations").header("Authorization", "Bearer " + superToken))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].email").value("nadia.alaoui@test.local"));

        // Page publique : vérification du jeton sans être connecté
        mvc.perform(get("/api/invitations/" + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("nadia.alaoui@test.local"))
                .andExpect(jsonPath("$.fullName").value("Nadia Alaoui"));
        mvc.perform(get("/api/invitations/jeton-invalide")).andExpect(status().isBadRequest());

        String accept = "{\"token\":\"" + token + "\",\"prenom\":\"Nadia\",\"nom\":\"Alaoui\","
                + "\"email\":\"nadia.alaoui@test.local\",\"password\":\"%s\"}";
        mvc.perform(post("/api/invitations/accept").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(accept, "court")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/invitations/accept").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(accept, "Nadia2026x")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.admin.username").value("nadia.alaoui"))
                .andExpect(jsonPath("$.admin.fullName").value("Nadia Alaoui"))
                .andExpect(jsonPath("$.admin.role").value("ADMIN"))
                .andExpect(jsonPath("$.admin.mustChangePassword").value(false));

        // Lien à usage unique, connexion avec l'email, plus d'invitation en attente
        mvc.perform(post("/api/invitations/accept").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(accept, "Nadia2026y")))
                .andExpect(status().isBadRequest());
        String nadiaToken = login("nadia.alaoui@test.local", "Nadia2026x");
        // Un admin normal ne peut ni voir ni envoyer d'invitations
        mvc.perform(get("/api/admins/invitations").header("Authorization", "Bearer " + nadiaToken))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admins/invitations").header("Authorization", "Bearer " + nadiaToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"x@test.local\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admins/invitations").header("Authorization", "Bearer " + superToken))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test @Order(15)
    void invitationResendRevokeAndUsernameCollision() throws Exception {
        MvcResult r = mvc.perform(post("/api/admins/invitations").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"nadia.alaoui@autre.local\"}"))
                .andExpect(status().isCreated()).andReturn();
        long id = body(r).get("invitation").get("id").asLong();
        String oldToken = tokenOf(body(r).get("inviteLink").asText());

        // Renvoyer : nouveau lien, l'ancien ne fonctionne plus
        MvcResult again = mvc.perform(post("/api/admins/invitations/" + id + "/resend")
                        .header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk()).andReturn();
        String newToken = tokenOf(body(again).get("inviteLink").asText());
        assertThat(newToken).isNotEqualTo(oldToken);
        mvc.perform(get("/api/invitations/" + oldToken)).andExpect(status().isBadRequest());

        // Même début d'email qu'un compte existant : nom d'utilisateur suffixé
        mvc.perform(post("/api/invitations/accept").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + newToken + "\",\"prenom\":\"Nadia\",\"nom\":\"Alaoui\","
                                + "\"email\":\"nadia.alaoui@autre.local\",\"password\":\"Nadia2026z\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin.username").value("nadia.alaoui2"));

        // Annulation
        MvcResult third = mvc.perform(post("/api/admins/invitations").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"karim@test.local\"}"))
                .andExpect(status().isCreated()).andReturn();
        long thirdId = body(third).get("invitation").get("id").asLong();
        String thirdToken = tokenOf(body(third).get("inviteLink").asText());
        mvc.perform(delete("/api/admins/invitations/" + thirdId).header("Authorization", "Bearer " + superToken))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/invitations/" + thirdToken)).andExpect(status().isBadRequest());
    }

    @Test @Order(16)
    void assistantNotConfiguredInTests() throws Exception {
        mvc.perform(get("/api/assistant/status")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/assistant/status").header("Authorization", "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(post("/api/assistant/chat").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messages\":[{\"role\":\"user\",\"content\":\"Bonjour\"}]}"))
                .andExpect(status().isServiceUnavailable());
    }
}
