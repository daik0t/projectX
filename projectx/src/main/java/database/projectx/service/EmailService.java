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
            String htmlContent = """
                <div style="display:flex;
                font-family: Segoe UI Variable Text, Segoe UI, system-ui, -apple-system, Roboto, Arial, sans-serif;
                font-size: 14px;
                line-height: 1.4;
                flex-direction: column;
                background: #ffffff;
                border: 1px solid  #e1dfdd;
                border-radius: 8px;
                padding: 30px;
                max-width: 400px;
                max-height: 250px;
                height: 100%;
                width: 100%;
                box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
                margin: auto;
                margin-top: 50px;
                ">
                    <h2 style="
                    font-size: 20px;
                    color: #201f1e;
                    text-align: center;
                    font-weight: 600;
                    margin-bottom: 16px;">
                    Сброс пароля</h2>
                    <div style="margin: 2px;">Вы запросили сброс пароля для вашей учетной записи.</div>
                    <div style="margin: 2px;">Если вы не запрашивали сброс пароля, просто проигнорируйте это письмо.</div>
                    <div style="margin: 2px;">Для создания нового пароля, нажмите на кнопку ниже:</div> 
                    <div style="display: flex; flex-direction: column; align-items: center;">    
                        <a href="__LINK__" style=" width: 150px; margin-top: 20px; padding: 10px 20px; text-align: center; background-color:  black; color: white; text-decoration: none; border-radius: 5px;">
                        Сбросить пароль
                        </a>
                    </div>
                    <p style=" text-align: center; color: #888; font-size: 12px;">Ссылка действительна в течение 15 минут.</p>
                </div>
                """.replace("__LINK__", resetLink);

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
            String htmlContent = """
                    <div style="
                    font-family: Segoe UI Variable Text, Segoe UI, system-ui, -apple-system, Roboto, Arial, sans-serif;
                    font-size: 14px;
                    line-height: 1.4;
                    display:flex;
                    flex-direction: column;
                    background: #ffffff;
                    border: 1px solid  #e1dfdd;
                    border-radius: 8px;
                    padding: 30px;
                    max-width: 400px;
                    width: 100%;
                    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
                    margin: auto;
                    margin-top: 50px;
                    ">
                        <h2 style="
                        font-size: 20px;
                        color: #201f1e;
                        text-align: center;
                        font-weight: 600;
                        margin-bottom: 16px;">
                        Подтверждение email</h2>
                        <div style="margin: 2px;">Пожалуйста, подтвердите ваш email, чтобы обезопасить аккаунт.</div>
                        <div style="margin: 2px;">Если вы не запрашивали это письмо, просто проигнорируйте его.</div>
                        <div style="margin: 2px;">Для подтверждения email, нажмите на кнопку ниже:</div> 
                        <div style="display: flex; flex-direction: column; align-items: center;">
                        <a href="__LINK__" style=" width: 150px; margin-top: 20px; padding: 10px 20px; text-align: center; background-color:  black; color: white; text-decoration: none; border-radius: 5px;">
                            Подтвердить email
                        </a>
                        </div>
                        <p style=" text-align: center; color: #888; font-size: 12px;">Ссылка действительна в течение 24 часов. </p>
                    </div>
                    """.replace("__LINK__", verificationLink);
            helper.setText(htmlContent, true);
            mailSender.send(message);

            log.info("Verification email send to {}", toEmail);
        } catch (MessagingException e) {
            log.error("Failed to send verification email to {}", toEmail, e);
        }


    }
}
