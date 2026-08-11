package com.portfolio.market.kafka;

import com.portfolio.market.dto.PortFolioItemSummary;
import com.portfolio.market.entities.LivePriceStore;
import com.portfolio.market.entities.Portfolio;
import com.portfolio.market.entities.StockPriceEvent;
import com.portfolio.market.repository.PortFolioRepository;
import com.portfolio.market.service.MarketDataService;
import com.portfolio.market.sse.SseEmitterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class KafkaConsumer {

    @Autowired
    private LivePriceStore store;

    @Autowired
    private PortFolioRepository repository;

    @Autowired
    private SseEmitterRegistry sseEmitterRegistry;

    @Autowired
    private MarketDataService marketDataService;

    @KafkaListener(topics = "stock-price-topic", groupId = "market-sse-group")
    public void consume(StockPriceEvent event) {
        log.info("SSE Processor received stock price event: symbol={} price={}", event.getSymbol(), event.getPrice());

        store.updatePrice(event.getSymbol(), event.getPrice());

        List<Portfolio> portfolios = repository.findByStockSymbol(event.getSymbol());

        if (portfolios.isEmpty()) {
            return;
        }

        for (Portfolio p : portfolios) {
            double currentValue    = p.getQuantity() * event.getPrice();
            double investedValue   = p.getQuantity() * p.getBuyPrice();
            double gainLoss        = currentValue - investedValue;
            double gainLossPercent = investedValue > 0 ? (gainLoss / investedValue) * 100 : 0;
            
            double upperTargetPrice = p.getBuyPrice() * (1 + p.getUpperLimit() / 100.0);
            double lowerTargetPrice = p.getBuyPrice() * (1 - p.getLowerLimit() / 100.0);

            boolean upperCrossed = event.getPrice() >= upperTargetPrice && p.getUpperLimit() > 0;
            boolean lowerCrossed = event.getPrice() <= lowerTargetPrice && p.getLowerLimit() > 0;

            String companyName = marketDataService.getValidStocks().getOrDefault(p.getStockSymbol(), p.getStockSymbol());
            PortFolioItemSummary itemSummary = new PortFolioItemSummary(
                    p.getId(),
                    p.getStockSymbol(),
                    companyName,
                    p.getQuantity(),
                    p.getBuyPrice(),
                    event.getPrice(),
                    currentValue,
                    investedValue,
                    gainLoss,
                    gainLossPercent,
                    p.getUpperLimit(),
                    p.getLowerLimit(),
                    upperCrossed,
                    lowerCrossed
            );

            // Push to the UI via SSE
            sseEmitterRegistry.sendPriceUpdate(p.getUserId(), itemSummary);
        }
    }
}
