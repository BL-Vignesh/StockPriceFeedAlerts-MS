package com.portfolio.market.controller;

import com.portfolio.market.dto.response.ApiResponse;
import com.portfolio.market.dto.response.MarketTickerResponse;
import com.portfolio.market.dto.StockPriceAlert;
import com.portfolio.market.entities.StockPriceEvent;
import com.portfolio.market.kafka.KafkaProducer;
import com.portfolio.market.service.MarketDataService;
import com.portfolio.market.sse.SseEmitterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping
@RequiredArgsConstructor
@Slf4j
public class MarketDataController {

    private final KafkaProducer kafkaProducer;
    private final SseEmitterRegistry sseEmitterRegistry;
    private final MarketDataService marketDataService;

    @PostMapping("/portfolio/publish")
    public ResponseEntity<String> publishPrice(@RequestBody StockPriceEvent event) {
        log.info("[API] POST /portfolio/publish → symbol={} price={}", event.getSymbol(), event.getPrice());
        kafkaProducer.publishPrice(event);
        return ResponseEntity.ok("Price event published: " + event.getSymbol() + " @ " + event.getPrice());
    }

    @GetMapping(value = "/portfolio/{userId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamPortfolioUpdates(@PathVariable Long userId) {
        log.info("[API] GET /portfolio/{}/stream (SSE)", userId);
        return sseEmitterRegistry.register(userId);
    }

    @PostMapping("/portfolio/sse/{userId}/alert")
    public ResponseEntity<Void> sendSseAlert(@PathVariable Long userId, @RequestBody StockPriceAlert alert) {
        log.info("[API INTERNAL] Forwarding Alert to user={}'s SSE stream: symbol={}", userId, alert.getSymbol());
        sseEmitterRegistry.sendAlert(userId, alert);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/api/market/ticker")
    public List<MarketTickerResponse> getLiveMarketTicker() {
        log.info("[API] GET /api/market/ticker (invoked by portfolio-service)");
        return marketDataService.getLiveMarketTicker();
    }

    @GetMapping("/api/market/stocks")
    public Map<String, String> getValidStocks() {
        log.info("[API] GET /api/market/stocks");
        return marketDataService.getValidStocks();
    }
}
