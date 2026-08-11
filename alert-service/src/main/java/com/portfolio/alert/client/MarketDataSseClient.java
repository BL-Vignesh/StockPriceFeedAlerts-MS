package com.portfolio.alert.client;

import com.portfolio.alert.dto.StockPriceAlert;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "market-data-service")
public interface MarketDataSseClient {

    @PostMapping("/portfolio/sse/{userId}/alert")
    void sendSseAlert(@PathVariable("userId") Long userId, @RequestBody StockPriceAlert alert);
}
