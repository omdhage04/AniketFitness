package com.aniket.aniketfitness.Service;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class OtpEmailService {
    private final RestClient restClient;
    private final String apiKey;
    private final String senderEmail;
    private final String senderName;

    public OtpEmailService(
        @Value("${app.brevo.api-key:}") String apiKey,
        @Value("${app.otp.sender-email:}") String senderEmail,
        @Value("${app.otp.sender-name:AniketFitness}") String senderName
    ) {
        this.apiKey = apiKey;
        this.senderEmail = senderEmail;
        this.senderName = senderName;
        this.restClient = RestClient.builder().baseUrl("https://api.brevo.com/v3").build();
    }

    public void sendOtp(String email, String code, String purpose) {
        if (apiKey.isBlank() || senderEmail.isBlank()) {
            throw new IllegalStateException("OTP email settings are missing. Configure the Brevo API key and sender email.");
        }
        boolean isLogin = "LOGIN".equals(purpose);
        String action = isLogin
            ? "sign in to your AniketFitness account"
            : "verify your email address for AniketFitness";
        String badgeLabel = isLogin ? "Sign-In Verification" : "Email Verification";
        String subject = isLogin
            ? "AniketFitness — Your Login Verification Code: " + code
            : "Welcome to AniketFitness — Email Verification Code: " + code;

        // Build individual digit tiles dynamically (supports 4, 6, or any length OTP)
        StringBuilder otpBoxes = new StringBuilder();
        char[] digits = code.toCharArray();
        for (int i = 0; i < digits.length; i++) {
            int delayMs = i * 70;
            String rightPad = (i < digits.length - 1) ? "padding-right:10px;" : "padding-right:0;";
            otpBoxes.append("<td class=\"otp-cell\" style=\"").append(rightPad).append("\">")
                .append("<div class=\"otp-box\" style=\"")
                .append("width:50px;height:58px;line-height:56px;text-align:center;")
                .append("background-color:#ffffff;border:2px solid #7c1d26;border-radius:12px;")
                .append("box-shadow:0 4px 0 #7c1d26, 0 8px 18px rgba(124,29,38,0.12);")
                .append("font-family:'SFMono-Regular',Consolas,-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;")
                .append("font-size:26px;font-weight:800;color:#141619;")
                .append("animation-delay:").append(delayMs).append("ms;")
                .append("\">")
                .append(digits[i])
                .append("</div></td>");
        }

        String html = """
            <!doctype html>
            <html lang="en" xmlns="http://www.w3.org/1999/xhtml">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <meta http-equiv="X-UA-Compatible" content="IE=edge" />
              <meta name="x-apple-disable-message-reformatting" />
              <meta name="format-detection" content="telephone=no,address=no,email=no,date=no,url=no" />
              <title>{{SUBJECT}}</title>
              <style>
                html, body {
                  margin: 0 !important;
                  padding: 0 !important;
                  width: 100% !important;
                  background-color: #ffffff !important;
                  -webkit-text-size-adjust: 100%;
                  -ms-text-size-adjust: 100%;
                }
                table, td {
                  border-collapse: collapse !important;
                  mso-table-lspace: 0pt !important;
                  mso-table-rspace: 0pt !important;
                }
                @keyframes fadeUp {
                  0% { opacity: 0; transform: translateY(8px); }
                  100% { opacity: 1; transform: translateY(0); }
                }
                @keyframes digitPop {
                  0% { opacity: 0; transform: translateY(6px) scale(0.92); }
                  100% { opacity: 1; transform: translateY(0) scale(1); }
                }
                .email-card {
                  animation: fadeUp 0.45s ease-out both;
                }
                .otp-box {
                  animation: digitPop 0.45s cubic-bezier(0.22, 1, 0.36, 1) both;
                }
                @media only screen and (max-width: 600px) {
                  .outer-wrap {
                    padding: 0 !important;
                  }
                  .email-card {
                    width: 100% !important;
                    max-width: 100% !important;
                    border-radius: 0 !important;
                  }
                  .content-pad {
                    padding: 24px 18px 20px !important;
                  }
                  .footer-pad {
                    padding: 20px 18px 24px !important;
                  }
                  .otp-cell {
                    padding-right: 6px !important;
                  }
                  .otp-cell:last-child {
                    padding-right: 0 !important;
                  }
                  .otp-box {
                    width: 42px !important;
                    height: 48px !important;
                    line-height: 48px !important;
                    font-size: 20px !important;
                    border-radius: 8px !important;
                  }
                }
              </style>
            </head>
            <body style="margin:0;padding:0;background-color:#ffffff;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#18181b;">
              <!-- Inbox Preheader -->
              <div style="display:none;max-height:0;overflow:hidden;opacity:0;mso-hide:all;font-size:1px;line-height:1px;color:#ffffff;">
                Your AniketFitness OTP is {{CODE}}. Valid for 5 minutes.&nbsp;&zwnj;&nbsp;&zwnj;&nbsp;&zwnj;
              </div>

              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="width:100%;background-color:#ffffff;">
                <tr>
                  <td align="center" class="outer-wrap" style="padding:0;">
                    <table role="presentation" width="100%" cellspacing="0" cellpadding="0" class="email-card" style="width:100%;max-width:100%;background-color:#ffffff;">

                      <!-- Top Burgundy + Charcoal Accent Strip -->
                      <tr>
                        <td style="height:5px;background:linear-gradient(90deg,#141619 0%,#7c1d26 50%,#991b2b 100%);font-size:0;line-height:0;">&nbsp;</td>
                      </tr>

                      <!-- Burgundy & Charcoal Header -->
                      <tr>
                        <td class="content-pad" style="background:linear-gradient(135deg,#141619 0%,#5e141c 62%,#7c1d26 100%);padding:28px 28px 24px;text-align:left;">
                          <table role="presentation" width="100%" cellspacing="0" cellpadding="0">
                            <tr>
                              <td style="font-size:22px;font-weight:800;letter-spacing:-0.4px;color:#ffffff;">
                                Aniket<span style="color:#f3b8be;">Fitness</span>
                              </td>
                              <td align="right" style="font-size:11px;font-weight:700;letter-spacing:0.8px;text-transform:uppercase;color:#f8d7da;">
                                {{BADGE_LABEL}}
                              </td>
                            </tr>
                          </table>
                        </td>
                      </tr>

                      <!-- Main Body -->
                      <tr>
                        <td class="content-pad" style="padding:32px 28px 28px;text-align:left;background-color:#ffffff;">

                          <!-- Greeting -->
                          <h1 style="margin:0 0 18px;font-size:22px;font-weight:700;color:#111827;letter-spacing:-0.3px;">
                            Hello,
                          </h1>

                          <!-- Clean Intro Copy -->
                          <p style="margin:0 0 6px;font-size:14.5px;line-height:1.65;color:#4b5563;">
                            Here is your One Time Password (OTP).
                          </p>
                          <p style="margin:0 0 30px;font-size:14.5px;line-height:1.65;color:#4b5563;">
                            Please enter this code to {{ACTION}}.
                          </p>

                          <!-- Individual Digit Boxes -->
                          <table role="presentation" cellspacing="0" cellpadding="0" align="center" style="margin:0 auto 30px;">
                            <tr>
                              {{OTP_BOXES}}
                            </tr>
                          </table>

                          <!-- Expiry Notice -->
                          <p style="margin:0 0 28px;font-size:14px;line-height:1.6;color:#4b5563;">
                            OTP will expire in <strong style="color:#111827;">5 minutes</strong>. Never share this code with anyone.
                          </p>

                          <!-- Sign-off -->
                          <p style="margin:0 0 4px;font-size:14px;color:#6b7280;">
                            Best Regards,
                          </p>
                          <p style="margin:0;font-size:14.5px;font-weight:800;color:#7c1d26;">
                            AniketFitness team.
                          </p>
                        </td>
                      </tr>

                      <!-- Clean Divider -->
                      <tr>
                        <td style="padding:0 24px;">
                          <div style="height:1px;background-color:#e5e7eb;font-size:0;line-height:0;">&nbsp;</div>
                        </td>
                      </tr>

                      <!-- Minimalist Centered Footer -->
                      <tr>
                        <td class="footer-pad" style="padding:22px 24px 28px;text-align:center;background-color:#fafafa;">
                          <p style="margin:0 0 6px;font-size:12.5px;font-weight:700;color:#141619;">
                            &copy; 2026 AniketFitness. All rights reserved.
                          </p>
                          <p style="margin:0 0 14px;font-size:12px;color:#4b5563;">
                            Built &amp; Powered by <strong style="color:#7c1d26;">Craftech Software</strong>
                          </p>
                          <p style="margin:0;font-size:11px;line-height:1.6;color:#9ca3af;">
                            This is an automated security email sent to <span style="color:#6b7280;">{{EMAIL}}</span>. Please do not reply directly to this message.<br />
                            If you did not request this verification code, you can safely ignore this email.
                          </p>
                        </td>
                      </tr>

                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
            """
            .replace("{{SUBJECT}}", escapeHtml(subject))
            .replace("{{BADGE_LABEL}}", escapeHtml(badgeLabel))
            .replace("{{ACTION}}", escapeHtml(action))
            .replace("{{CODE}}", escapeHtml(code))
            .replace("{{OTP_BOXES}}", otpBoxes.toString())
            .replace("{{EMAIL}}", escapeHtml(email));

        Map<String, Object> body = Map.of(
            "sender", Map.of("name", senderName, "email", senderEmail),
            "to", List.of(Map.of("email", email)),
            "subject", subject,
            "htmlContent", html
        );
        restClient.post()
            .uri("/smtp/email")
            .header("api-key", apiKey)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .retrieve()
            .toBodilessEntity();
    }

    private static String escapeHtml(String raw) {
        if (raw == null) return "";
        return raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }
}
