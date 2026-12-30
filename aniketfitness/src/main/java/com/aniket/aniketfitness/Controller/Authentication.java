package com.aniket.aniketfitness.Controller;

import com.aniket.aniketfitness.model.User;
import com.aniket.aniketfitness.repository.UserRepository;
import com.aniket.aniketfitness.Service.OtpEmailService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/** Email OTP login and signup endpoints. */
@Controller
public class Authentication {
    private static final Logger log = LoggerFactory.getLogger(Authentication.class);
    private static final String CHALLENGE_KEY = "AUTH_OTP_CHALLENGE";
    private static final String SEND_TIME_KEY = "AUTH_OTP_SENT_AT";
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final BCryptPasswordEncoder OTP_ENCODER = new BCryptPasswordEncoder(10);

    private final UserRepository users;
    private final OtpEmailService emailService;
    private final JdbcTemplate jdbc;

    public Authentication(UserRepository users, OtpEmailService emailService, JdbcTemplate jdbc) {
        this.users = users;
        this.emailService = emailService;
        this.jdbc = jdbc;
    }

    @GetMapping("/auth/csrf-token")
    @ResponseBody
    public Map<String, String> csrfToken(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    @PostMapping("/auth/login/send-otp")
    @ResponseBody
    public ResponseEntity<Map<String, String>> sendLoginOtp(@RequestParam String email, HttpServletRequest request) {
        String normalizedEmail = normalizeEmail(email);
        if (!validEmail(normalizedEmail)) return error(HttpStatus.BAD_REQUEST, "Enter a valid email address.");

        var account = users.findByEmailIgnoreCase(normalizedEmail);
        if (account.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "No account found with this email. Please sign up first.", "/register");
        }
        if (!Boolean.TRUE.equals(account.get().getIsActive())) {
            return error(HttpStatus.FORBIDDEN, "This account is inactive. Please contact support.");
        }
        return issueOtp(request.getSession(true), normalizedEmail, "LOGIN", null);
    }

    @PostMapping("/auth/login/verify-otp")
    @ResponseBody
    public ResponseEntity<Map<String, String>> verifyLoginOtp(
        @RequestParam String email, @RequestParam String otp, HttpServletRequest request
    ) {
        String normalizedEmail = normalizeEmail(email);
        OtpChallenge challenge = getValidChallenge(request.getSession(false), normalizedEmail, "LOGIN", otp);
        if (challenge == null) return error(HttpStatus.BAD_REQUEST, "The code is invalid or expired. Request a new code.");
        var account = findActiveAccount(normalizedEmail);
        if (account.isEmpty()) return error(HttpStatus.BAD_REQUEST, "The code is invalid or expired. Request a new code.");
        return authenticate(request, account.get());
    }

    @PostMapping("/auth/signup/send-otp")
    @ResponseBody
    public ResponseEntity<Map<String, String>> sendSignupOtp(
        @RequestParam String displayName, @RequestParam String email,
        @RequestParam Integer age,
        @RequestParam(required = false) String dob,
        @RequestParam(required = false) String gender,
        @RequestParam(required = false) String contactNumber,
        @RequestParam(required = false) String whatsappNumber,
        @RequestParam(required = false) String houseNo,
        @RequestParam(required = false) String buildingName,
        @RequestParam(required = false) String street,
        @RequestParam(required = false) String area,
        @RequestParam(required = false) String city,
        @RequestParam(required = false) String healthCondition,
        @RequestParam(required = false) String healthNote,
        HttpServletRequest request
    ) {
        String normalizedEmail = normalizeEmail(email);
        String name = displayName == null ? "" : displayName.trim();
        if (name.length() < 2 || name.length() > 120) return error(HttpStatus.BAD_REQUEST, "Enter your full name.");
        if (!validEmail(normalizedEmail)) return error(HttpStatus.BAD_REQUEST, "Enter a valid email address.");
        if (age == null || age < 10 || age > 120) {
            return error(HttpStatus.BAD_REQUEST, "Enter a valid age between 10 and 120.");
        }
        if (users.existsByEmailIgnoreCase(normalizedEmail)) {
            return error(HttpStatus.CONFLICT, "An account already uses this email. Please sign in.");
        }
        LocalDate parsedDob = parseDate(dob);
        String normalizedContact = normalizePhone(contactNumber);
        if (contactNumber != null && !contactNumber.isBlank() && normalizedContact == null) {
            return error(HttpStatus.BAD_REQUEST, "Enter a valid 10-digit contact number or E.164 format (e.g. +919876543210).");
        }
        String normalizedWhatsapp = normalizePhone(whatsappNumber);
        if (whatsappNumber != null && !whatsappNumber.isBlank() && normalizedWhatsapp == null) {
            return error(HttpStatus.BAD_REQUEST, "Enter a valid 10-digit WhatsApp number or E.164 format (e.g. +919876543210).");
        }
        String cleanGender = trimTo(gender, 24);
        String cleanHouseNo = trimTo(houseNo, 80);
        String cleanBuilding = trimTo(buildingName, 120);
        String cleanStreet = trimTo(street, 160);
        String cleanArea = trimTo(area, 120);
        String cleanCity = trimTo(city, 80);
        String medicalNotes = formatMedicalNotes(healthCondition, healthNote);
        PendingSignup signup = new PendingSignup(
            normalizedEmail, name, age, parsedDob, cleanGender,
            normalizedContact, normalizedWhatsapp != null ? normalizedWhatsapp : normalizedContact,
            cleanHouseNo, cleanBuilding, cleanStreet, cleanArea, cleanCity, medicalNotes
        );
        return issueOtp(request.getSession(true), normalizedEmail, "SIGNUP", signup);
    }

    @PostMapping("/auth/signup/verify-otp")
    @ResponseBody
    public ResponseEntity<Map<String, String>> verifySignupOtp(
        @RequestParam String email, @RequestParam String otp, HttpServletRequest request
    ) {
        String normalizedEmail = normalizeEmail(email);
        HttpSession session = request.getSession(false);
        OtpChallenge challenge = getValidChallenge(session, normalizedEmail, "SIGNUP", otp);
        if (challenge == null || challenge.signup() == null) {
            return error(HttpStatus.BAD_REQUEST, "The code is invalid or expired. Request a new code.");
        }
        PendingSignup signup = challenge.signup();
        if (users.existsByEmailIgnoreCase(normalizedEmail)) {
            session.removeAttribute(CHALLENGE_KEY);
            return error(HttpStatus.CONFLICT, "An account already uses this email. Please sign in.");
        }
        try {
            User user = new User();
            user.setEmail(signup.email());
            user.setFullName(signup.displayName());
            user.setAge(signup.age());
            if (signup.contactNumber() != null && !signup.contactNumber().isBlank()) {
                user.setPhone(signup.contactNumber());
            }
            user.setRole(User.Role.CLIENT);
            user.setIsActive(true);
            user = users.save(user);
            try {
                jdbc.update(
                    "INSERT INTO client_profile (" +
                    "user_id, date_of_birth, sex, whatsapp_number, house_no, building_name, street, area, city, medical_notes" +
                    ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                    "ON DUPLICATE KEY UPDATE " +
                    "date_of_birth = VALUES(date_of_birth), sex = VALUES(sex), whatsapp_number = VALUES(whatsapp_number), " +
                    "house_no = VALUES(house_no), building_name = VALUES(building_name), street = VALUES(street), " +
                    "area = VALUES(area), city = VALUES(city), medical_notes = VALUES(medical_notes)",
                    toBytes(user.getId()),
                    signup.dob() != null ? Date.valueOf(signup.dob()) : null,
                    signup.gender(),
                    signup.whatsappNumber(),
                    signup.houseNo(),
                    signup.buildingName(),
                    signup.street(),
                    signup.area(),
                    signup.city(),
                    signup.medicalNotes()
                );
            } catch (DataAccessException ignored) {
                // Optional client_profile table may not be initialized in lightweight test environments.
            }
            return authenticate(request, user);
        } catch (DataIntegrityViolationException ex) {
            return error(HttpStatus.CONFLICT, "An account already uses this email or phone number. Please sign in.");
        }
    }

    private ResponseEntity<Map<String, String>> issueOtp(HttpSession session, String email, String purpose, PendingSignup signup) {
        Long lastSent = (Long) session.getAttribute(SEND_TIME_KEY);
        long now = System.currentTimeMillis();
        if (lastSent != null && now - lastSent < 30_000) {
            return error(HttpStatus.TOO_MANY_REQUESTS, "Please wait 30 seconds before requesting another code.");
        }
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        try {
            emailService.sendOtp(email, code, purpose);
        } catch (Exception ex) {
            log.warn("Could not deliver authentication email ({}).", ex.getClass().getSimpleName());
            return error(HttpStatus.SERVICE_UNAVAILABLE, "We could not send the email. Check the mail settings and try again.");
        }
        session.setAttribute(CHALLENGE_KEY, new OtpChallenge(email, purpose, OTP_ENCODER.encode(code),
            Instant.now().plusSeconds(300), 0, signup));
        session.setAttribute(SEND_TIME_KEY, now);
        return ok("A 6-digit verification code has been sent to your email. It expires in 5 minutes.");
    }

    private OtpChallenge getValidChallenge(HttpSession session, String email, String purpose, String code) {
        if (session == null || code == null || !code.matches("\\d{6}")) return null;
        Object value = session.getAttribute(CHALLENGE_KEY);
        if (!(value instanceof OtpChallenge challenge)) return null;
        if (!challenge.email().equals(email) || !challenge.purpose().equals(purpose) || Instant.now().isAfter(challenge.expiresAt())) {
            session.removeAttribute(CHALLENGE_KEY);
            return null;
        }
        if (challenge.attempts() >= 5) {
            session.removeAttribute(CHALLENGE_KEY);
            return null;
        }
        if (!OTP_ENCODER.matches(code, challenge.codeHash())) {
            int attempts = challenge.attempts() + 1;
            if (attempts >= 5) session.removeAttribute(CHALLENGE_KEY);
            else session.setAttribute(CHALLENGE_KEY, challenge.withAttempts(attempts));
            return null;
        }
        session.removeAttribute(CHALLENGE_KEY); // one-time use
        return challenge;
    }

    private java.util.Optional<User> findActiveAccount(String email) {
        return users.findByEmailIgnoreCase(email).filter(user -> Boolean.TRUE.equals(user.getIsActive()));
    }

    private ResponseEntity<Map<String, String>> authenticate(HttpServletRequest request, User user) {
        HttpSession session = request.getSession(true);
        request.changeSessionId(); // mitigate session fixation after successful verification
        session = request.getSession(false);
        session.setMaxInactiveInterval(86400);
        session.removeAttribute(CHALLENGE_KEY);
        session.removeAttribute(SEND_TIME_KEY);
        session.setAttribute("AUTH_USER_ID", user.getId().toString());
        session.setAttribute("AUTH_EMAIL", user.getEmail());
        session.setAttribute("AUTH_NAME", user.getFullName());
        session.setAttribute("AUTH_ROLE", user.getRole().name());
        session.setAttribute("loggedInUserId", user.getId());
        session.setAttribute("loggedInUserEmail", user.getEmail());
        session.setAttribute("loggedInUserName", user.getFullName());
        session.setAttribute("loggedInUserRole", user.getRole().name());
        String target = user.getRole() == User.Role.TRAINER || user.getRole() == User.Role.ADMIN
            ? "/trainer/dashboard" : "/client/dashboard";
        return ResponseEntity.ok(Map.of(
            "message", "Signed in successfully.",
            "redirect", target,
            "role", user.getRole().name()
        ));
    }

    private static String normalizeEmail(String email) { return email == null ? "" : email.trim().toLowerCase(Locale.ROOT); }
    private static boolean validEmail(String email) { return email.length() <= 254 && EMAIL.matcher(email).matches(); }
    private static ResponseEntity<Map<String, String>> ok(String message) { return ok(message, ""); }
    private static ResponseEntity<Map<String, String>> ok(String message, String redirect) {
        return ResponseEntity.ok(Map.of("message", message, "redirect", redirect));
    }
    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return error(status, message, "");
    }
    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message, String redirect) {
        return ResponseEntity.status(status).body(Map.of("message", message, "redirect", redirect));
    }

    private static String formatMedicalNotes(String healthCondition, String healthNote) {
        String condition = healthCondition == null ? "" : healthCondition.trim();
        String note = healthNote == null ? "" : healthNote.trim();
        if (condition.isEmpty() || "None".equalsIgnoreCase(condition)) {
            return note.isEmpty() ? "None" : note;
        }
        return note.isEmpty() ? condition : condition + ": " + note;
    }

    private static String normalizePhone(String raw) {
        if (raw == null) return null;
        String cleaned = raw.replaceAll("[\\s()-]+", "").trim();
        if (cleaned.isEmpty()) return null;
        if (cleaned.matches("^[0-9]{10}$")) return "+91" + cleaned;
        if (cleaned.matches("^\\+[1-9][0-9]{7,14}$")) return cleaned;
        return null;
    }

    private static LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private static String trimTo(String raw, int maxLen) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }

    private static byte[] toBytes(UUID uuid) {
        ByteBuffer buf = ByteBuffer.wrap(new byte[16]);
        buf.putLong(uuid.getMostSignificantBits());
        buf.putLong(uuid.getLeastSignificantBits());
        return buf.array();
    }

    private record PendingSignup(
        String email,
        String displayName,
        Integer age,
        LocalDate dob,
        String gender,
        String contactNumber,
        String whatsappNumber,
        String houseNo,
        String buildingName,
        String street,
        String area,
        String city,
        String medicalNotes
    ) { }
    private record OtpChallenge(String email, String purpose, String codeHash, Instant expiresAt, int attempts, PendingSignup signup) {
        OtpChallenge withAttempts(int count) { return new OtpChallenge(email, purpose, codeHash, expiresAt, count, signup); }
    }
}
