package com.portfolio.workflow.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component("realTimeEmailDelegate")
public class RealTimeEmailDelegate implements JavaDelegate {

    private static final Logger log = LoggerFactory.getLogger(RealTimeEmailDelegate.class);

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:noreply@stockalerts.com}")
    private String fromEmail;

    @Override
    public void execute(DelegateExecution execution) throws Exception {
        String toEmail = (String) execution.getVariable("userEmail");
        String symbol = (String) execution.getVariable("stockSymbol");
        Object price = execution.getVariable("currentPrice");
        Object limit = execution.getVariable("alertUpperLimit");

        log.info("📧 [REAL-TIME EMAIL DELEGATE] Triggering Email for Stock: {} | Price: ${} | Threshold: ${} | To: {}", 
                symbol, price, limit, toEmail);

        if (mailSender != null && toEmail != null && !toEmail.trim().isEmpty()) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(fromEmail);
                message.setTo(toEmail);
                message.setSubject("🚨 Real-Time Alert: " + symbol + " Price Breached Upper Limit!");
                message.setText(String.format(
                    "Hello,\n\nYour stock alert for %s has been breached in real time!\n" +
                    "Current Market Price: $%s\n" +
                    "Configured Upper Threshold: $%s\n\n" +
                    "Dispatched live via Camunda Workflow Engine.", symbol, price, limit
                ));

                mailSender.send(message);
                log.info("✅ Live email successfully dispatched to inbox: {}", toEmail);
                execution.setVariable("emailSentStatus", "SENT_SUCCESSFULLY_TO_" + toEmail);
            } catch (Exception e) {
                log.error("Failed to send live SMTP email: {}", e.getMessage());
                execution.setVariable("emailSentStatus", "TRIGGERED_LOGGED (SMTP Error: " + e.getMessage() + ")");
            }
        } else {
            log.info("Email simulated for recipient: {}. Configure spring.mail in application.yaml to dispatch live SMTP emails.", toEmail);
            execution.setVariable("emailSentStatus", "REALTIME_ALERT_TRIGGERED_FOR_" + toEmail);
        }
    }
}
