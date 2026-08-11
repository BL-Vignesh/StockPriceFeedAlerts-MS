package com.portfolio.market.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockPriceAlert {
    private Long userId;
    private String symbol;
    private Double currentPrice;
    private Double limitCrossed;
    private String alertType;
    private String message;
}
