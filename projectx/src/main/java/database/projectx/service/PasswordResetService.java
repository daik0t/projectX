package database.projectx.service;

import database.projectx.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import database.projectx.exception.BadRequestException;
import database.projectx.model.User;

@Service 
public class PasswordResetService {
    private static final String PREFIX = "pwd_reset";
    private static final Duration TTL = Duration.ofMinutes(15);
    private static  final SecureRandom RANDOM = new SecureRandom();
    
    private final UserRepository userRepository;
    private final TokenStorageService tokenStorageService;

    public PasswordResetService(TokenStorageService tokenStorageService, UserRepository userRepository) {
        this.tokenStorageService = tokenStorageService;
        this.userRepository = userRepository;
    }

    @Transactional 
    public String createResetToken(User user) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        tokenStorageService.saveForOwner(PREFIX, sha256Hex(rawToken), user.getId().toString(), TTL);

        return rawToken;
    }
    
    @Transactional(readOnly = true)
    public User validAndConsumeToken (String rawToken){
        String userIdStr = tokenStorageService.consume(PREFIX, sha256Hex(rawToken));
        if (userIdStr == null) {
            throw new BadRequestException("Недействительная или просроченная ссылка");
        }
        return userRepository.findById(Long.parseLong(userIdStr)).orElseThrow(() -> new BadRequestException("Пользователь не найден"));
    }

    private static String sha256Hex(String input){
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
