package com.wishmas.notifications;

/**
 * Responsive, branded HTML (plus plain text) for every notification e-mail. All values are escaped;
 * links are built only from the configured frontend URL plus an app-relative path.
 */
final class NotificationEmailTemplate {

    record Rendered(String subject, String text, String html) {}

    private NotificationEmailTemplate() {}

    static Rendered render(String recipientName, String title, String body, String eventName, String actionUrl, String preferencesUrl) {
        String name = oneLine(recipientName, "there");
        String subject = oneLine(title, "Wishmas update");
        String safeBody = body == null ? "" : body.replaceAll("[\\p{Cntrl}&&[^\\n]]", " ").trim();
        String eventLine = eventName == null ? "" : oneLine(eventName, "");

        StringBuilder text = new StringBuilder()
                .append("Hi ").append(name).append(",\n\n")
                .append(subject).append("\n\n")
                .append(safeBody).append("\n\n");
        if (actionUrl != null) {
            text.append("Open Wishmas: ").append(actionUrl).append("\n\n");
        }
        text.append("You get this e-mail because of your Wishmas notification settings. Change them here:\n")
                .append(preferencesUrl).append("\n\nWishmas - Secret Santa, made simple\n");

        String button = actionUrl == null
                ? ""
                : "<p style=\"margin:24px 0\"><a href=\"" + escape(actionUrl)
                        + "\" style=\"display:inline-block;background:#8a1220;color:#ffffff;text-decoration:none;padding:12px 24px;border-radius:8px;font-weight:bold\">Open Wishmas</a></p>"
                        + "<p style=\"margin:0 0 8px;color:#564b44;font-size:13px\">If the button does not work, copy this link into your browser:<br><span style=\"word-break:break-all\">"
                        + escape(actionUrl) + "</span></p>";
        String eventBlock = eventLine.isEmpty()
                ? ""
                : "<p style=\"margin:0 0 12px;color:#8a6d1f;font-size:13px;text-transform:uppercase;letter-spacing:.08em\">" + escape(eventLine) + "</p>";
        String html = """
                <!doctype html>
                <html lang="en"><head><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="color-scheme" content="light"></head>
                <body style="margin:0;padding:16px;background:#fbf7f2;font-family:Georgia,'Times New Roman',serif;color:#1f1714">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0"><tr><td align="center">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="max-width:560px;background:#ffffff;border-radius:12px;overflow:hidden;border:1px solid #e8ddd2">
                <tr><td style="background:#8a1220;padding:20px 28px;color:#ffffff;font-size:22px;letter-spacing:.5px">&#127873; Wishmas</td></tr>
                <tr><td style="padding:28px;font-family:Arial,Helvetica,sans-serif;font-size:16px;line-height:1.5">
                %1$s
                <h1 style="margin:0 0 12px;font-family:Georgia,serif;font-size:22px;line-height:1.3">%2$s</h1>
                <p style="margin:0 0 8px">Hi %3$s,</p>
                <p style="margin:0 0 8px">%4$s</p>
                %5$s
                <hr style="border:none;border-top:1px solid #e8ddd2;margin:24px 0">
                <p style="margin:0;color:#6f625a;font-size:12px">You get this e-mail because of your Wishmas notification settings. <a href="%6$s" style="color:#8a1220">Change notification settings</a>.</p>
                </td></tr></table></td></tr></table></body></html>
                """
                .formatted(eventBlock, escape(subject), escape(name), escape(safeBody).replace("\n", "<br>"), button, escape(preferencesUrl));
        return new Rendered(subject, text.toString(), html);
    }

    static String oneLine(String value, String fallback) {
        String cleaned = value == null ? "" : value.replaceAll("\\p{Cntrl}", " ").trim();
        return cleaned.isEmpty() ? fallback : cleaned;
    }

    static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
