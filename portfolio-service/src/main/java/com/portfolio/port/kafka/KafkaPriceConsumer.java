package com.portfolio.port.kafka;

import com.portfolio.port.entities.LivePriceStore;
import com.portfolio.port.entities.StockPriceEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaPriceConsumer {

    private final LivePriceStore store;

    @KafkaListener(topics = "stock-price-topic", groupId = "portfolio-price-group")
    public void consume(StockPriceEvent event) {
        log.info("Updating local price cache: symbol={} price={}", event.getSymbol(), event.getPrice());
        store.updatePrice(event.getSymbol(), event.getPrice());
    }
}
