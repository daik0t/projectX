package database.projectx.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;

@Slf4j 
@Service 
public class EmailService {
    private final JavaMailSender mailSender;

    @Value("${spring.mail.from:daikot3@mail.ru}")
    public String fromAddress;

    EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendPasswordResetEmail(String toEmail, String resetLink){
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject("Сброс пароля в ProjectX");

            //TODO: Слава сделай красивое письмо
            String htmlContent = """
                <div style="font-family: Arial, sans-serif; padding: 20px;">
                    <h2>Сброс пароля</h2>
                    <p>Вы запросили сброс пароля для вашей учетной записи.</p>
                    <p>Чтобы создать новый пароль, нажмите на кнопку ниже:</p>
                    <a href="%s" style="display: inline-block; padding: 10px 20px; background-color: #007bff; color: white; text-decoration: none; border-radius: 5px;">
                        Сбросить пароль
                    </a>
                    <p style="color: #888; font-size: 12px;">Ссылка действительна в течение 15 минут. Если вы не запрашивали сброс пароля, просто проигнорируйте это письмо.</p>
                </div>
                """.formatted(resetLink);

            helper.setText(htmlContent, true);
            mailSender.send(message);
            
            log.info("Password reset email sent successfully to: {}", toEmail);
        } catch (MessagingException e) {
            log.error("Failed to send password reset email to {}", toEmail, e);
            throw new RuntimeException("Не удалось отправить письмо", e);
        }
    }

    public void sendVerificationEmail(String toEmail, String verificationLink){
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject("Подтверждение пароля в ProjectX");

            //TODO: Слава сделай красивое письмо
            String htmlContent = """
                     <div style="font-family: Arial, sans-serif; padding: 20px;">
                        <h2>Подтверждение email</h2>
                        <p>Пожалуйста, подтвердите ваш email, чтобы обезопасить аккаунт.</p>
                        <a href="%s" style="display: inline-block; padding: 10px 20px; background-color: #007bff; color: white; text-decoration: none; border-radius: 5px;">
                            Подтвердить email
                        </a>
                        <p>Ссылка действительна в течение 24 часов. Если вы не запрашивали это письмо, просто проигнорируйте его.</p>
                    </div>
                    """.formatted(verificationLink);
            helper.setText(htmlContent);
            mailSender.send(message);

            log.info("Verification email send to {}", toEmail);
        } catch (MessagingException e) {
            log.error("Failed to send verification email to {}", toEmail, e);
        }


    }
}
