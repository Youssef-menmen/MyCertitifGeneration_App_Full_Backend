package com.emsi.certgen.service;

import org.springframework.web.util.HtmlUtils;

/** Emails de compte (bienvenue, réinitialisation) aux couleurs EMSI. */
public final class EmailTemplates {

    private EmailTemplates() {}

    public static String layout(String title, String innerHtml) {
        return """
                <!DOCTYPE html>
                <html lang="fr"><head><meta charset="utf-8"><title>%s</title></head>
                <body style="margin:0;padding:0;background:#f5f7f5;font-family:Arial,Helvetica,sans-serif;color:#1e1e1e;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f5f7f5;padding:24px 0;">
                    <tr><td align="center">
                      <table role="presentation" width="600" cellpadding="0" cellspacing="0" style="max-width:600px;width:100%%;background:#ffffff;border-radius:10px;overflow:hidden;border:1px solid #dbe3dd;">
                        <tr><td style="background:#700d1f;color:#ffffff;padding:18px 24px;font-size:18px;font-weight:bold;">EMSI &middot; École Marocaine des Sciences de l'Ingénieur</td></tr>
                        <tr><td style="height:4px;background:#d73f16;line-height:4px;font-size:0;">&nbsp;</td></tr>
                        <tr><td style="padding:24px;font-size:15px;line-height:1.6;">%s</td></tr>
                        <tr><td style="padding:14px 24px;background:#f3f6f4;color:#575656;font-size:12px;">EMSI &middot; Membre de Honoris United Universities</td></tr>
                      </table>
                    </td></tr>
                  </table>
                </body></html>
                """.formatted(HtmlUtils.htmlEscape(title), innerHtml);
    }

    private static String button(String url, String label) {
        return "<p style=\"margin:24px 0;\"><a href=\"" + HtmlUtils.htmlEscape(url)
                + "\" style=\"background:#700d1f;color:#ffffff;text-decoration:none;padding:12px 22px;border-radius:6px;font-weight:bold;display:inline-block;\">"
                + HtmlUtils.htmlEscape(label) + "</a></p>";
    }

    public static String resetPasswordHtml(String name, String link, long validityMinutes) {
        String hours = validityMinutes % 60 == 0 ? (validityMinutes / 60) + " h" : validityMinutes + " min";
        return layout("Réinitialisation du mot de passe",
                "<p>Bonjour " + HtmlUtils.htmlEscape(name) + ",</p>"
                        + "<p>Une réinitialisation de votre mot de passe a été demandée sur le générateur de certificats EMSI.</p>"
                        + button(link, "Choisir un nouveau mot de passe")
                        + "<p>Ce lien est valable " + hours + ". Si vous n'êtes pas à l'origine de cette demande, ignorez cet email.</p>");
    }

    public static String resetPasswordText(String name, String link, long validityMinutes) {
        return "Bonjour " + name + ",\n\nPour choisir un nouveau mot de passe, ouvrez ce lien (valable "
                + validityMinutes + " minutes) :\n" + link
                + "\n\nSi vous n'êtes pas à l'origine de cette demande, ignorez cet email.";
    }

    public static String welcomeHtml(String name, String username, String siteUrl) {
        return layout("Bienvenue",
                "<p>Bonjour " + HtmlUtils.htmlEscape(name) + ",</p>"
                        + "<p>Un compte administrateur a été créé pour vous sur le <strong>générateur de certificats EMSI</strong>.</p>"
                        + "<p>Votre identifiant : <strong>" + HtmlUtils.htmlEscape(username) + "</strong><br>"
                        + "Votre mot de passe temporaire vous sera communiqué par le super administrateur. "
                        + "Vous devrez le changer à votre première connexion.</p>"
                        + button(siteUrl, "Accéder au site"));
    }

    public static String welcomeText(String name, String username, String siteUrl) {
        return "Bonjour " + name + ",\n\nUn compte administrateur a été créé pour vous sur le générateur de certificats EMSI.\n"
                + "Identifiant : " + username + "\n"
                + "Votre mot de passe temporaire vous sera communiqué par le super administrateur ; "
                + "vous devrez le changer à votre première connexion.\n\nAccéder au site : " + siteUrl;
    }

    private static String days(long hours) {
        if (hours % 24 == 0) {
            long d = hours / 24;
            return d + (d > 1 ? " jours" : " jour");
        }
        return hours + " h";
    }

    public static String invitationHtml(String name, String invitedBy, String link, long validityHours) {
        String hello = name == null || name.isBlank() ? "Bonjour," : "Bonjour " + HtmlUtils.htmlEscape(name) + ",";
        return layout("Invitation",
                "<p>" + hello + "</p>"
                        + "<p><strong>" + HtmlUtils.htmlEscape(invitedBy) + "</strong> vous invite à rejoindre le "
                        + "<strong>générateur de certificats EMSI</strong> en tant qu'administrateur.</p>"
                        + "<p>Cliquez sur le bouton ci-dessous pour créer votre compte : vous choisirez votre nom, "
                        + "votre email de connexion et votre mot de passe.</p>"
                        + button(link, "Créer mon compte")
                        + "<p>Ce lien est personnel et valable " + days(validityHours) + ". "
                        + "Si vous ne vous attendiez pas à cette invitation, ignorez cet email.</p>");
    }

    public static String invitationText(String name, String invitedBy, String link, long validityHours) {
        String hello = name == null || name.isBlank() ? "Bonjour," : "Bonjour " + name + ",";
        return hello + "\n\n" + invitedBy + " vous invite à rejoindre le générateur de certificats EMSI en tant "
                + "qu'administrateur.\n\nCréez votre compte (valable " + days(validityHours) + ") :\n" + link
                + "\n\nSi vous ne vous attendiez pas à cette invitation, ignorez cet email.";
    }
}
