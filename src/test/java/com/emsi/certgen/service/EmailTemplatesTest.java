package com.emsi.certgen.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EmailTemplatesTest {

    @Test
    void resetEmailContainsLinkAndValidity() {
        String html = EmailTemplates.resetPasswordHtml("Sara", "https://site/reset-password?token=abc", 120);
        assertThat(html).contains("https://site/reset-password?token=abc").contains("2 h");
        assertThat(EmailTemplates.resetPasswordText("Sara", "https://l", 120)).contains("https://l");
    }

    @Test
    void namesAreEscaped() {
        assertThat(EmailTemplates.welcomeHtml("<b>Sara</b>", "sara", "https://site/login"))
                .contains("&lt;b&gt;Sara&lt;/b&gt;")
                .doesNotContain("<b>Sara</b>");
    }
}
