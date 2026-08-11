package com.portfolio.alert.kafka;

import com.portfolio.alert.client.MarketDataSseClient;
import com.portfolio.alert.dto.StockPriceAlert;
import com.portfolio.alert.entities.Portfolio;
import com.portfolio.alert.entities.StockPriceEvent;
import com.portfolio.alert.repository.PortFolioRepository;
import com.portfolio.alert.service.AlertGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaPriceConsumer {

    private final PortFolioRepository repository;
    private final AlertGenerator alertGenerator;
    private final MarketDataSseClient sseClient;

    @KafkaListener(topics = "stock-price-topic", groupId = "alert-group")
    public void consume(StockPriceEvent event) {
        log.info("Alert Service checking prices for: symbol={} price={}", event.getSymbol(), event.getPrice());

        List<Portfolio> portfolios = repository.findByStockSymbol(event.getSymbol());

        for (Portfolio p : portfolios) {
            double upperTargetPrice = p.getBuyPrice() * (1 + p.getUpperLimit() / 100.0);
            double lowerTargetPrice = p.getBuyPrice() * (1 - p.getLowerLimit() / 100.0);

            boolean upperCrossed = event.getPrice() >= upperTargetPrice && p.getUpperLimit() > 0;
            boolean lowerCrossed = event.getPrice() <= lowerTargetPrice && p.getLowerLimit() > 0;

            if (upperCrossed && !p.isUpperAlertSent()) {
                p.setUpperAlertSent(true);
                p.setLowerAlertSent(false);
                repository.save(p);

                StockPriceAlert alert = new StockPriceAlert(
                        p.getUserId(), p.getStockSymbol(), event.getPrice(), upperTargetPrice, "UPPER",
                        "Alert: " + p.getStockSymbol() + " crossed your upper limit of " + p.getUpperLimit() + "% (\u20B9" + (Math.round(upperTargetPrice * 100.0) / 100.0) + ")"
                );

                // Notify UI via Feign client
                try {
                    sseClient.sendSseAlert(p.getUserId(), alert);
                } catch (Exception e) {
                    log.warn("Failed to propagate SSE alert to market-data-service: {}", e.getMessage());
                }

                // Process email via RabbitMQ
                alertGenerator.processAndSendAlert(alert);
                log.info("Upper limit alert sent → userId={} symbol={}", p.getUserId(), p.getStockSymbol());
            }

            if (lowerCrossed && !p.isLowerAlertSent()) {
                p.setLowerAlertSent(true);
                p.setUpperAlertSent(false);
                repository.save(p);

                StockPriceAlert alert = new StockPriceAlert(
                        p.getUserId(), p.getStockSymbol(), event.getPrice(), lowerTargetPrice, "LOWER",
                        "Alert: " + p.getStockSymbol() + " dropped below your lower limit of " + p.getLowerLimit() + "% (\u20B9" + (Math.round(lowerTargetPrice * 100.0) / 100.0) + ")"
                );

                // Notify UI via Feign client
                try {
                    sseClient.sendSseAlert(p.getUserId(), alert);
                } catch (Exception e) {
                    log.warn("Failed to propagate SSE alert to market-data-service: {}", e.getMessage());
                }

                // Process email via RabbitMQ
                alertGenerator.processAndSendAlert(alert);
                log.info("Lower limit alert sent → userId={} symbol={}", p.getUserId(), p.getStockSymbol());
            }
        }
    }
}
