package database.projectx.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import database.projectx.exception.BadRequestException;
import database.projectx.exception.ResourceNotFoundException;
import database.projectx.model.UserEmails;
import database.projectx.repository.UserEmailsRepository;

@Service 
public class EmailVerificationService {
    private final EmailService emailService;
    private static final String PREFIX = "email_verify";
    private static final Duration TTL = Duration.ofHours(24);
    private static final SecureRandom RANDOM = new SecureRandom();
    
    @Value ("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;
    
    private final TokenStorageService tokenStorageService;
    private final UserEmailsRepository userEmailsRepository;

    public EmailVerificationService (UserEmailsRepository userEmailsRepository, TokenStorageService tokenStorageService, EmailService emailService){
        this.userEmailsRepository = userEmailsRepository;
        this.tokenStorageService = tokenStorageService;
        this.emailService = emailService;
    }

    @Transactional 
    public String createVerificationToken(UserEmails userEmails) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawTaken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        tokenStorageService.saveForOwner(PREFIX, sha256Hex(rawTaken), userEmails.getId().toString(), TTL);
        return rawTaken;
    }

    @Transactional 
    public void verifyEmail(String rawToken) {
        String idStr = tokenStorageService.consume(PREFIX, sha256Hex(rawToken));
        if (idStr == null) {
            throw new BadRequestException("Недействительная или просроченная ссылка");
        }

        UserEmails userEmails = userEmailsRepository.findById(Long.parseLong(idStr)).orElseThrow(() -> new BadRequestException("Email не найден"));

        if (Boolean.TRUE.equals(userEmails.getIsVerified())) {
            throw new BadRequestException("Email уже подтвержден");
        }
        userEmails.setIsVerified(true);
        userEmailsRepository.save(userEmails);
    }

    @Transactional 
    public void sendVerificationEmail(Long userId){
        UserEmails userEmails = userEmailsRepository.findByUserId(userId).orElseThrow(() -> new ResourceNotFoundException("Email не привязан к аккаунту"));

        if (Boolean.TRUE.equals(userEmails.getIsVerified())){
            throw new BadRequestException("Email уже подтвержден");
        }

        String rawToken = createVerificationToken(userEmails);
        String link = frontendUrl + "/verify-email?token=" + rawToken;
        emailService.sendVerificationEmail(userEmails.getEmail(), link);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e){
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
