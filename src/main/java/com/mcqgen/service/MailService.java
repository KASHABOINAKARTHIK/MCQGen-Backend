package com.mcqgen.service;

import com.mcqgen.entity.OtpPurpose;
import com.mcqgen.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.HtmlUtils;
import java.util.List;
import java.util.Map;

/** Sends transactional email through the Brevo (formerly Sendinblue) v3 API. */
@Service
public class MailService {
    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final String ENDPOINT = "https://api.brevo.com/v3/smtp/email";

    private final RestClient http;
    private final String apiKey, fromEmail, fromName;
    private final boolean devLogOtp;

    public MailService(@Value("${app.mail.brevo-api-key}") String apiKey,
                       @Value("${app.mail.from-email}") String fromEmail,
                       @Value("${app.mail.from-name}") String fromName,
                       @Value("${app.mail.dev-log-otp}") boolean devLogOtp) {
    	
//    	// TEMPORARY DEBUG LOG
//        log.info("--- DEBUG BREVO CONFIG ---");
//        log.info("API Key is null/blank? {}", apiKey == null || apiKey.isBlank());
//        log.info("API Key length: {}", apiKey != null ? apiKey.length() : 0);
//        log.info("API Key prefix: {}", apiKey != null && apiKey.length() > 10 ? apiKey.substring(0, 10) + "..." : apiKey);
//        log.info("--------------------------");
        
        
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(5_000);
        f.setReadTimeout(10_000);
        this.http = RestClient.builder().requestFactory(f).build();
        this.apiKey = apiKey; this.fromEmail = fromEmail; this.fromName = fromName; this.devLogOtp = devLogOtp;
    }

    public void sendOtp(String to, String name, OtpPurpose purpose, String code, long ttlMinutes) {
        if (apiKey.isBlank() || fromEmail.isBlank()) {
            if (devLogOtp) { log.warn("[DEV ONLY] {} code for {}: {}", purpose, to, code); return; }
            log.error("Brevo is not configured (BREVO_API_KEY / MAIL_FROM_EMAIL)");
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Email service is not available right now.");
        }
        boolean signup = purpose == OtpPurpose.REGISTER;
        String subject = signup ? "Your MCQGen verification code" : "Your MCQGen password reset code";
        String intro = signup ? "Use this code to finish creating your MCQGen account."
                              : "Use this code to reset your MCQGen password.";
        String hello = (name == null || name.isBlank()) ? "Hello," : "Hello " + HtmlUtils.htmlEscape(name) + ",";
        String html = """
            <div style="font-family:Georgia,serif;max-width:480px;margin:0 auto;color:#1f1e1c;line-height:1.5">
              <p>%s</p>
              <p>%s</p>
              <p style="font-size:32px;letter-spacing:8px;font-weight:bold;margin:24px 0">%s</p>
              <p>This code expires in %d minutes. If you did not request it, you can ignore this email.</p>
              <p style="color:#6b6861;font-size:13px">MCQGen</p>
            </div>""".formatted(hello, intro, code, ttlMinutes);
        String text = intro + "\n\nCode: " + code + "\nExpires in " + ttlMinutes + " minutes.\nIf you did not request this, ignore this email.";

        Map<String, Object> recipient = (name == null || name.isBlank())
            ? Map.of("email", to) : Map.of("email", to, "name", name);
        Map<String, Object> body = Map.of(
            "sender", Map.of("name", fromName, "email", fromEmail),
            "to", List.of(recipient),
            "subject", subject, "htmlContent", html, "textContent", text);
        try {
            http.post().uri(ENDPOINT).header("api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                .body(body).retrieve().toBodilessEntity();
        } catch (Exception e) {
            log.error("Brevo send failed: {}", e.toString());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "We could not send the email. Please try again shortly.");
        }
    }
}
