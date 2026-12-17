// Тут будет бизнес-логика по работе с пользователем когда нибудь, а пока простые методы 
package database.projectx.service;

import database.projectx.dto.UserResponse;
import database.projectx.exception.BadRequestException;
import database.projectx.exception.DuplicateResourceException;
import database.projectx.model.User;
import database.projectx.model.UserEmails;
import database.projectx.repository.UserEmailsRepository;
import database.projectx.repository.UserRepository;
import database.projectx.repository.VerificationTokenRepository;
import database.projectx.security.CustomUserDetails;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service 
public class UserService {
    private final EmailService emailService;

    private final EmailVerivicationService emailVerivicationService;

    private final VerificationTokenRepository verificationTokenRepository;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;
    
    private final UserRepository userRepository;
    private final UserEmailsRepository userEmailsRepository;

    public UserService(
        UserRepository userRepository,
        UserEmailsRepository userEmailsRepository, VerificationTokenRepository verificationTokenRepository, EmailVerivicationService emailVerivicationService, EmailService emailService
    ){
        this.userRepository = userRepository;
        this.userEmailsRepository = userEmailsRepository;
        this.verificationTokenRepository = verificationTokenRepository;
        this.emailVerivicationService = emailVerivicationService;
        this.emailService = emailService;
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User createUser(User user){
        return userRepository.save(user);
    }

    public UserResponse getMe(Authentication authentication) {
    CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new IllegalStateException("user not found"));

        UserEmails email = userEmailsRepository.findByEmail(principal.getEmail())
                .orElseThrow(() -> new IllegalStateException("email not found"));
        
        return UserResponse.from(user, email);   
    }

    @Transactional 
    public void attachEmail(Long userId, String newEmail) {
        if (userEmailsRepository.existsByEmail(newEmail)) {
            throw new DuplicateResourceException("email", "Этот email уже используется");
        }

        UserEmails userEmails = userEmailsRepository.findByUserId(userId).orElseGet(
            () -> {
                User user = userRepository.getReferenceById(userId);
                UserEmails ue = new UserEmails();
                ue.setUser(user);
                ue.setIsVerified(false);
                return ue;
            }
        );
        if (Boolean.TRUE.equals(userEmails.getIsVerified()) && userEmails.getEmail() != null) {
            throw new BadRequestException("У вас уже есть подтвержденный email");
        }

        userEmails.setEmail(newEmail);
        userEmails.setIsVerified(false);
        userEmailsRepository.save(userEmails);

        verificationTokenRepository.deleteByUserEmail(userEmails);
        String rawToken = emailVerivicationService.createVerificationToken(userEmails);

        String link = frontendUrl + "/verify?token=" + rawToken;
        emailService.sendVerificationEmail(newEmail, link);
    }
}
