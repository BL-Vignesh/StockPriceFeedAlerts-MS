package com.portfolio.market.dto.response;

import lombok.*;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class MarketTickerResponse {
    private String ticker;
    private String companyName;
    private double currentPrice;
    private double change;
    private double changePercent;
    private String direction;
}
