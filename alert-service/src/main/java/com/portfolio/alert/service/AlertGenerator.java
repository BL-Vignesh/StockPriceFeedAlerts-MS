package com.portfolio.alert.service;

import com.portfolio.alert.config.RabbitMQConfig;
import com.portfolio.alert.dto.StockPriceAlert;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class AlertGenerator {

    private final RabbitTemplate rabbitTemplate;

    public void processAndSendAlert(StockPriceAlert alert) {
        log.info("Generating alert for {} to RabbitMQ...", alert.getSymbol());
        rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.ROUTING_KEY, alert);
        log.info("Alert successfully dispatched to Queue for User: {}", alert.getUserId());
    }
}
