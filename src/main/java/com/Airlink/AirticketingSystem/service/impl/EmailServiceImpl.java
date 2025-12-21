package com.Airlink.AirticketingSystem.service.impl;

import com.Airlink.AirticketingSystem.service.EmailService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import com.Airlink.AirticketingSystem.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class EmailServiceImpl implements EmailService {

    @Autowired(required = false)
    private JavaMailSender emailSender;

    @Value("${app.email.from:noreply@airlink.com}")
    private String fromEmail;

    @Async
    @Override
    public void sendSimpleMessage(String to, String subject, String text) {
        if (emailSender == null) {
            System.out.println("WARN: JavaMailSender not configured. Email to: " + to + " Subject: " + subject
                    + " \nContent: " + text);
            // In production, we might want to throw here too, but for dev without
            // credentials it's fine.
            // But if credentials ARE set and fail, we need to know.
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            emailSender.send(message);
        } catch (Exception e) {
            System.err.println("Failed to send email: " + e.getMessage());
            // Rethrow so the controller catches it (or global handler)
            throw new BadRequestException("Failed to send email: " + e.getMessage());
        }
    }

    @Async
    @Override
    public void sendHtmlMessage(String to, String subject, String htmlBody) {
        if (emailSender == null) {
            System.out.println("WARN: JavaMailSender not configured. Email to: " + to + " Subject: " + subject
                    + " \nContent: " + htmlBody);
            return;
        }
        try {
            MimeMessage message = emailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);

            emailSender.send(message);
        } catch (Exception e) {
            System.err.println("Failed to send HTML email: " + e.getMessage());
            throw new BadRequestException("Failed to send email: " + e.getMessage());
        }
    }
}
