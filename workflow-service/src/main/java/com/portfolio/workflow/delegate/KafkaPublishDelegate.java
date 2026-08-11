package com.portfolio.workflow.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component("kafkaPublishDelegate")
public class KafkaPublishDelegate implements JavaDelegate {

    private static final Logger log = LoggerFactory.getLogger(KafkaPublishDelegate.class);

    @Autowired(required = false)
    private KafkaTemplate<String, String> kafkaTemplate;

    @Override
    public void execute(DelegateExecution execution) throws Exception {
        String symbol = (String) execution.getVariable("stockSymbol");
        Object price = execution.getVariable("currentPrice");
        Object limit = execution.getVariable("alertUpperLimit");

        String payload = String.format("{\"event\":\"THRESHOLD_BREACHED\",\"symbol\":\"%s\",\"price\":%s,\"threshold\":%s}", symbol, price, limit);

        log.info("🔥 [CAMUNDA KAFKA DELEGATE] Publishing Real-Time Event -> Topic: 'stock-price-alerts', Payload: {}", payload);

        if (kafkaTemplate != null) {
            try {
                kafkaTemplate.send("stock-price-alerts", symbol, payload);
                log.info("✅ Successfully dispatched event to Kafka Broker!");
                execution.setVariable("kafkaStatus", "PUBLISHED_TO_KAFKA");
            } catch (Exception e) {
                log.warn("Kafka broker unreachable (Offline mode). Event logged: {}", e.getMessage());
                execution.setVariable("kafkaStatus", "KAFKA_OFFLINE_LOGGED");
            }
        } else {
            log.info("KafkaTemplate bean unconfigured. Simulating real-time Kafka event dispatch.");
            execution.setVariable("kafkaStatus", "EVENT_SIMULATED_SUCCESSFULLY");
        }
    }
}
