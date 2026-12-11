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
        String action = purpose.equals("LOGIN") ? "sign in" : "finish creating your account";
        String html = "<div style=\"font-family:Arial,sans-serif;max-width:520px;margin:auto\">"
            + "<h2>AniketFitness verification</h2><p>Use this code to " + action + ":</p>"
            + "<p style=\"font-size:32px;font-weight:bold;letter-spacing:8px\">" + code + "</p>"
            + "<p>This code expires in 5 minutes. If you did not request it, ignore this email.</p></div>";
        Map<String, Object> body = Map.of(
            "sender", Map.of("name", senderName, "email", senderEmail),
            "to", List.of(Map.of("email", email)),
            "subject", "Your AniketFitness verification code",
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
}
