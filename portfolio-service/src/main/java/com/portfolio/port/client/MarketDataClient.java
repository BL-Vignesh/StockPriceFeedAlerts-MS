package com.portfolio.port.client;

import com.portfolio.port.dto.response.MarketTickerResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.Map;

@FeignClient(name = "market-data-service")
public interface MarketDataClient {

    @GetMapping("/api/market/ticker")
    List<MarketTickerResponse> getLiveMarketTicker();

    @GetMapping("/api/market/stocks")
    Map<String, String> getValidStocks();
}
