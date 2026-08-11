package com.portfolio.market.entities;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LivePriceStore {

    private final Map<String, Double> priceMap = new ConcurrentHashMap<>();

    public void updatePrice(String symbol, Double price) {
        priceMap.put(symbol, price);
    }

    public Double getPrice(String symbol) {
        return priceMap.getOrDefault(symbol, 0.0);
    }
}
