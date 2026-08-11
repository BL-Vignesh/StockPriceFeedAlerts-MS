package com.portfolio.alert.service;

import com.portfolio.alert.config.RabbitMQConfig;
import com.portfolio.alert.dto.StockPriceAlert;
import com.portfolio.alert.entities.AlertHistory;
import com.portfolio.alert.entities.Portfolio;
import com.portfolio.alert.entities.User;
import com.portfolio.alert.repository.AlertHistoryRepository;
import com.portfolio.alert.repository.PortFolioRepository;
import com.portfolio.alert.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
public class AlertConsumer {

    @Value("${spring.mail.username}")
    private String fromEmail;

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private PortFolioRepository portFolioRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AlertHistoryRepository alertHistoryRepository;

    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void consumeAlert(StockPriceAlert alert) {
        log.info("Received Alert from RabbitMQ Queue for Symbol: {}", alert.getSymbol());

        Optional<User> optUser = userRepository.findById(alert.getUserId());
        if (optUser.isEmpty()) {
            log.warn("User ID {} not found. Aborting email dispatch.", alert.getUserId());
            return;
        }
        
        String userEmail = optUser.get().getEmail();

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(userEmail); 
            message.setSubject("Stock Price Alert: " + alert.getSymbol());
            message.setText(alert.getMessage() + "\n\nCurrent Price: \u20B9" + alert.getCurrentPrice() + 
                            "\n" + alert.getAlertType() + " Limit: \u20B9" + alert.getLimitCrossed());
            
            mailSender.send(message);
            log.info("Email Alert Dispatched successfully from host {} to real inbox: {}", fromEmail, userEmail);

            // Save Alert History
            AlertHistory history = new AlertHistory();
            history.setUserId(alert.getUserId());
            history.setStockSymbol(alert.getSymbol());
            history.setAlertType(alert.getAlertType());
            history.setTriggeredPrice(alert.getCurrentPrice());
            history.setLimitCrossed(alert.getLimitCrossed());
            history.setMessage(alert.getMessage());
            history.setTimestamp(LocalDateTime.now());
            history.setStatus("DISPATCHED");
            alertHistoryRepository.save(history);

            // Update database limit flag
            List<Portfolio> holdings = portFolioRepository.findByStockSymbol(alert.getSymbol());
            for (Portfolio p : holdings) {
                if (p.getUserId().equals(alert.getUserId())) {
                    if ("UPPER".equals(alert.getAlertType())) {
                        p.setUpperAlertSent(true);
                        p.setLowerAlertSent(false);
                    } else if ("LOWER".equals(alert.getAlertType())) {
                        p.setLowerAlertSent(true);
                        p.setUpperAlertSent(false);
                    }
                    portFolioRepository.save(p);
                    break;
                }
            }
        } catch (Exception e) {
            log.error("Failed to send email alert for userId={} stock={}: {}", alert.getUserId(), alert.getSymbol(), e.getMessage());
            
            // Save Alert History as FAILED
            AlertHistory history = new AlertHistory();
            history.setUserId(alert.getUserId());
            history.setStockSymbol(alert.getSymbol());
            history.setAlertType(alert.getAlertType());
            history.setTriggeredPrice(alert.getCurrentPrice());
            history.setLimitCrossed(alert.getLimitCrossed());
            history.setMessage(alert.getMessage());
            history.setTimestamp(LocalDateTime.now());
            history.setStatus("FAILED");
            alertHistoryRepository.save(history);
        }
    }
}
