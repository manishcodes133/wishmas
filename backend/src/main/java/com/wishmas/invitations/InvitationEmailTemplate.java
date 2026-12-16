package com.wishmas.invitations;

import com.wishmas.memberships.MembershipRole;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The invitation e-mail content, kept apart from sending and from business rules. Every
 * user-supplied value (organization name, inviter name, personal message) is escaped in the HTML
 * part and stripped of control characters in the subject and plain-text part.
 */
final class InvitationEmailTemplate {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy 'at' HH:mm 'UTC'", Locale.ENGLISH).withZone(ZoneOffset.UTC);

    record Rendered(String subject, String text, String html) {}

    private InvitationEmailTemplate() {}

    static Rendered render(InvitationMessage m) {
        String org = oneLine(m.organizationName());
        String inviter = oneLine(m.inviterName());
        String role = m.role() == MembershipRole.ADMIN ? "an admin" : "a member";
        String expires = DATE.format(m.expiresAt());
        String note = m.personalMessage() == null ? "" : m.personalMessage().trim();

        String subject = inviter + " invited you to join " + org + " on Wishmas";

        StringBuilder text = new StringBuilder();
        text.append("Hi,\n\n")
                .append(inviter).append(" invited you to join \"").append(org).append("\" on Wishmas as ").append(role).append(".\n\n");
        if (!note.isEmpty()) {
            text.append("Their message:\n").append(note.replaceAll("[\\p{Cntrl}&&[^\\n]]", " ")).append("\n\n");
        }
        text.append("Accept the invitation here:\n").append(m.link()).append("\n\n")
                .append("This invitation can be used once and expires on ").append(expires).append(".\n")
                .append("You will need to sign in (or create an account) with this email address.\n\n")
                .append("If you were not expecting this invitation, ignore this email and nothing will happen.\n")
                .append("Never share this link: anyone with it could try to use it.\n\n")
                .append("Wishmas - Secret Santa, made simple\n");

        String messageBlock = note.isEmpty()
                ? ""
                : "<blockquote style=\"margin:16px 0;padding:12px 16px;border-left:4px solid #d4af37;background:#fbf7f2;color:#3f3631\">"
                        + escape(note).replace("\n", "<br>") + "</blockquote>";
        String html = """
                <!doctype html>
                <html lang="en"><body style="margin:0;padding:24px;background:#fbf7f2;font-family:Georgia,'Times New Roman',serif;color:#1f1714">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0"><tr><td align="center">
                <table role="presentation" width="560" cellspacing="0" cellpadding="0" style="max-width:560px;background:#ffffff;border-radius:12px;overflow:hidden;border:1px solid #e8ddd2">
                <tr><td style="background:#8a1220;padding:20px 28px;color:#ffffff;font-size:22px;letter-spacing:.5px">&#127873; Wishmas</td></tr>
                <tr><td style="padding:28px;font-family:Arial,Helvetica,sans-serif;font-size:16px;line-height:1.5">
                <h1 style="margin:0 0 12px;font-family:Georgia,serif;font-size:24px">You're invited to %1$s</h1>
                <p style="margin:0 0 8px"><strong>%2$s</strong> invited you to join <strong>%1$s</strong> on Wishmas as %3$s.</p>
                %4$s
                <p style="margin:24px 0"><a href="%5$s" style="display:inline-block;background:#8a1220;color:#ffffff;text-decoration:none;padding:12px 24px;border-radius:8px;font-weight:bold">Accept invitation</a></p>
                <p style="margin:0 0 8px;color:#564b44;font-size:14px">This invitation can be used once and expires on %6$s. You will need to sign in or create an account with this email address.</p>
                <p style="margin:16px 0 0;color:#564b44;font-size:13px">If the button does not work, copy this link into your browser:<br><span style="word-break:break-all">%5$s</span></p>
                <hr style="border:none;border-top:1px solid #e8ddd2;margin:24px 0">
                <p style="margin:0;color:#6f625a;font-size:12px">Security note: if you were not expecting this invitation, ignore this email and nothing will happen. Never share this link; anyone who has it could try to use it.</p>
                </td></tr></table></td></tr></table></body></html>
                """
                .formatted(escape(org), escape(inviter), role, messageBlock, escape(m.link()), escape(expires));
        return new Rendered(subject, text.toString(), html);
    }

    /** Removes line breaks and other control characters so a value cannot add headers or lines. */
    static String oneLine(String value) {
        String cleaned = value == null ? "" : value.replaceAll("\\p{Cntrl}", " ").trim();
        return cleaned.isEmpty() ? "someone" : cleaned;
    }

    static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
