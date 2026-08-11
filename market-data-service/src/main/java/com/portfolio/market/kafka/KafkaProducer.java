package com.portfolio.market.kafka;

import com.portfolio.market.entities.StockPriceEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publishPrice(StockPriceEvent event) {
        log.info("[KAFKA] Publishing stock price event to topic 'stock-price-topic': symbol={} price={}",
                event.getSymbol(), event.getPrice());
        kafkaTemplate.send("stock-price-topic", event.getSymbol(), event);
    }
}
