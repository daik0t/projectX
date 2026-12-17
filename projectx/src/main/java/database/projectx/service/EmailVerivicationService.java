package database.projectx.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import database.projectx.exception.BadRequestException;
import database.projectx.exception.ResourceNotFoundException;
import database.projectx.model.UserEmails;
import database.projectx.model.VerificationToken;
import database.projectx.repository.UserEmailsRepository;
import database.projectx.repository.VerificationTokenRepository;

@Service 
public class EmailVerivicationService {

    private static final long TTL_HOURS = 24;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Value ("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;
    
    private final VerificationTokenRepository tokenRepository;
    private final EmailService emailService;
    private final UserEmailsRepository userEmailsRepository;

    public EmailVerivicationService (VerificationTokenRepository tokenRepository, UserEmailsRepository userEmailsRepository, EmailService emailService){
        this.tokenRepository = tokenRepository;
        this.userEmailsRepository = userEmailsRepository;
        this.emailService = emailService;
    }

    @Transactional 
    public String createVerificationToken(UserEmails userEmails) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawTaken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        VerificationToken token = new VerificationToken();
        token.setUserEmail(userEmails);
        token.setTokenHash(sha256Hex(rawTaken));
        token.setExpiresAt(LocalDateTime.now().plusHours(TTL_HOURS));
        tokenRepository.save(token);

        return rawTaken;
    }

    @Transactional 
    public void verifyEmail(String rawToken) {
        String hash = sha256Hex(rawToken);

        VerificationToken token = tokenRepository.findByTokenHash(hash).orElseThrow(() -> new BadRequestException("Недействительная ссылка"));

        if (token.getUsedAt() != null) {
            throw new BadRequestException("Email уже был подтвержден");
        }

        if (token.getExpiresAt().isBefore(LocalDateTime.now())){
            throw new BadRequestException("Срок действия ссылки истек");
        }

        int affected = tokenRepository.markUsed(hash, LocalDateTime.now());
        if (affected == 0) {
            throw new BadRequestException("Ссылка была уже использована");
        }

        UserEmails userEmails = token.getUserEmail();
        userEmails.setIsVerified(true);
        userEmailsRepository.save(userEmails);
    }

    @Transactional 
    public void sendVerificationEmail(Long userId){
        UserEmails userEmails = userEmailsRepository.findByUserId(userId).orElseThrow(() -> new ResourceNotFoundException("Email не привязан к аккаунту"));

        if (Boolean.TRUE.equals(userEmails.getIsVerified())){
            throw new BadRequestException("Email уже подтвержден");
        }

        tokenRepository.deleteByUserEmail(userEmails);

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
