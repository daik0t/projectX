package database.projectx.controller;

import database.projectx.dto.VerifyEmailRequest;
import database.projectx.security.CustomUserDetails;
import database.projectx.service.EmailVerificationService;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;


@RestController 
@RequestMapping("/api/auth")
public class VerificationEmailController {
    private final EmailVerificationService emailVerificationService;

    VerificationEmailController(EmailVerificationService emailVerivicationService) {
        this.emailVerificationService = emailVerivicationService;
    }

    @PostMapping("/send-verification")
    public ResponseEntity<Map<String, String>> sendVerificationEmail(@AuthenticationPrincipal CustomUserDetails principal) {
        emailVerificationService.sendVerificationEmail(principal.getId());
        
        return ResponseEntity.ok(Map.of("message", "Письмо для подтверждения отправлено"));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request){
        emailVerificationService.verifyEmail(request.token());
        return ResponseEntity.ok(Map.of("message", "Email успешно подтвержден"));
    }
    
}
