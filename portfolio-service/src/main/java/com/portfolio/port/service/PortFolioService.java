package com.portfolio.port.service;

import com.portfolio.port.client.MarketDataClient;
import com.portfolio.port.client.UserClient;
import com.portfolio.port.dto.PortfolioDetailResponse;
import com.portfolio.port.dto.PortFolioItemSummary;
import com.portfolio.port.dto.PortFolioSummary;
import com.portfolio.port.dto.response.MarketTickerResponse;
import com.portfolio.port.entities.LivePriceStore;
import com.portfolio.port.entities.Portfolio;
import com.portfolio.port.repository.PortFolioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class PortFolioService {

    private final PortFolioRepository repository;
    private final LivePriceStore store;
    private final MarketDataClient marketDataClient;
    private final UserClient userClient;

    public PortFolioSummary getPortfolio(Long userId) {
        List<Portfolio> stocks = repository.findByUserId(userId);
        double totalValue = 0;
        double investedValue = 0;
        for (Portfolio p : stocks) {
            double currentPrice = store.getPrice(p.getStockSymbol());
            totalValue += p.getQuantity() * currentPrice;
            investedValue += p.getQuantity() * p.getBuyPrice();
        }
        return new PortFolioSummary(totalValue, totalValue - investedValue);
    }

    public PortfolioDetailResponse getPortfolioDetail(Long userId) {
        List<Portfolio> stocks = repository.findByUserId(userId);

        double totalValue = 0;
        double totalInvested = 0;
        List<PortFolioItemSummary> items = new ArrayList<>();

        Map<String, String> validStocks = marketDataClient.getValidStocks();

        for (Portfolio p : stocks) {
            double currentPrice = store.getPrice(p.getStockSymbol());
            double currentValue = p.getQuantity() * currentPrice;
            double invested = p.getQuantity() * p.getBuyPrice();
            double gainLoss = currentValue - invested;
            double gainLossPercent = invested > 0 ? (gainLoss / invested) * 100 : 0;
            boolean upperCrossed = currentPrice >= p.getUpperLimit() && p.getUpperLimit() > 0;
            boolean lowerCrossed = currentPrice <= p.getLowerLimit() && p.getLowerLimit() > 0;
            String companyName = validStocks.getOrDefault(p.getStockSymbol(), p.getStockSymbol());

            items.add(new PortFolioItemSummary(
                    p.getId(),
                    p.getStockSymbol(),
                    companyName,
                    p.getQuantity(),
                    p.getBuyPrice(),
                    currentPrice,
                    currentValue,
                    invested,
                    gainLoss,
                    gainLossPercent,
                    p.getUpperLimit(),
                    p.getLowerLimit(),
                    upperCrossed,
                    lowerCrossed));

            totalValue += currentValue;
            totalInvested += invested;
        }

        double totalGainLoss = totalValue - totalInvested;
        double totalGainLossPercent = totalInvested > 0 ? (totalGainLoss / totalInvested) * 100 : 0;

        return new PortfolioDetailResponse(
                userId,
                totalValue,
                totalInvested,
                totalGainLoss,
                totalGainLossPercent,
                items);
    }

    @Transactional
    public List<Portfolio> saveBulkFromExcel(MultipartFile file, Long userId) {
        if (!userClient.checkUserExists(userId)) {
            throw new RuntimeException("User not found with ID: " + userId);
        }

        List<Portfolio> savedPortfolios = new ArrayList<>();
        Map<String, String> validStocks = marketDataClient.getValidStocks();

        try (InputStream is = file.getInputStream();
             Workbook workbook = WorkbookFactory.create(is)) {

            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                if (row.getRowNum() == 0) continue; // Skip header

                Cell symbolCell = row.getCell(0);
                if (symbolCell == null || symbolCell.getStringCellValue().trim().isEmpty()) continue;

                String symbol = symbolCell.getStringCellValue().trim().toUpperCase();

                if (!validStocks.containsKey(symbol)) {
                    continue; // Skip invalid stocks
                }

                int quantity = (int) getNumericValue(row.getCell(1));
                double buyPrice = getNumericValue(row.getCell(2));
                double upperLimit = getNumericValue(row.getCell(3));
                double lowerLimit = getNumericValue(row.getCell(4));

                Portfolio tempVal = new Portfolio();
                tempVal.setStockSymbol(symbol);
                tempVal.setQuantity(quantity);
                tempVal.setBuyPrice(buyPrice);
                tempVal.setUpperLimit(upperLimit);
                tempVal.setLowerLimit(lowerLimit);
                try {
                    validatePortfolio(tempVal);
                } catch (IllegalArgumentException e) {
                    log.warn("[BULK UPLOAD] Skipping invalid row for symbol={}: {}", symbol, e.getMessage());
                    continue;
                }

                Optional<Portfolio> existingOpt = repository.findByUserId(userId)
                    .stream()
                    .filter(p -> p.getStockSymbol().equals(symbol))
                    .findFirst();

                if (existingOpt.isPresent()) {
                    Portfolio existing = existingOpt.get();
                    existing.setQuantity(quantity);
                    existing.setBuyPrice(buyPrice);
                    existing.setUpperLimit(upperLimit);
                    existing.setLowerLimit(lowerLimit);
                    existing.setUpperAlertSent(false);
                    existing.setLowerAlertSent(false);
                    savedPortfolios.add(repository.save(existing));
                } else {
                    Portfolio newPortfolio = new Portfolio();
                    newPortfolio.setUserId(userId);
                    newPortfolio.setStockSymbol(symbol);
                    newPortfolio.setQuantity(quantity);
                    newPortfolio.setBuyPrice(buyPrice);
                    newPortfolio.setUpperLimit(upperLimit);
                    newPortfolio.setLowerLimit(lowerLimit);
                    newPortfolio.setUpperAlertSent(false);
                    newPortfolio.setLowerAlertSent(false);
                    savedPortfolios.add(repository.save(newPortfolio));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse Excel file: " + e.getMessage());
        }

        return savedPortfolios;
    }

    private double getNumericValue(Cell cell) {
        if (cell == null) return 0.0;
        switch (cell.getCellType()) {
            case NUMERIC: 
                return cell.getNumericCellValue();
            case STRING: 
                try {
                    return Double.parseDouble(cell.getStringCellValue().trim());
                } catch (NumberFormatException e) {
                    return 0.0;
                }
            default: return 0.0;
        }
    }

    @Transactional
    public Portfolio savePortfolio(Portfolio p) {
        log.debug("[PORTFOLIO] Saving portfolio for user: {} symbol: {}", p.getUserId(), p.getStockSymbol());
        if (!userClient.checkUserExists(p.getUserId())) {
            throw new RuntimeException("User not found with ID: " + p.getUserId());
        }
        
        Map<String, String> validStocks = marketDataClient.getValidStocks();
        String symbol = p.getStockSymbol().toUpperCase();
        if (!validStocks.containsKey(symbol)) {
            throw new RuntimeException("Invalid stock symbol: " + p.getStockSymbol());
        }
        
        p.setStockSymbol(symbol);
        validatePortfolio(p);

        Optional<Portfolio> existingOpt = repository.findByUserId(p.getUserId())
                .stream()
                .filter(existing -> existing.getStockSymbol().equals(symbol))
                .findFirst();

        if (existingOpt.isPresent()) {
            Portfolio existing = existingOpt.get();
            existing.setQuantity(p.getQuantity());
            existing.setBuyPrice(p.getBuyPrice());
            existing.setUpperLimit(p.getUpperLimit());
            existing.setLowerLimit(p.getLowerLimit());
            existing.setUpperAlertSent(false); 
            existing.setLowerAlertSent(false); 
            return repository.save(existing);
        }

        return repository.save(p);
    }

    @Transactional
    public Portfolio updatePortfolio(Long id, Portfolio updatedData) {
        Portfolio existing = repository.findById(id).orElseThrow(() -> new RuntimeException("Holding not found"));
        
        if (updatedData.getStockSymbol() != null) {
            updatedData.setStockSymbol(updatedData.getStockSymbol().toUpperCase());
        }
        validatePortfolio(updatedData);

        if(existing.getStockSymbol().equals(updatedData.getStockSymbol()) && id.equals(existing.getId()) && Objects.equals(updatedData.getUserId(), existing.getUserId())) {
            existing.setQuantity(updatedData.getQuantity());
            existing.setBuyPrice(updatedData.getBuyPrice());

            if (existing.getUpperLimit() != updatedData.getUpperLimit()) {
                existing.setUpperAlertSent(false);
            }
            if (existing.getLowerLimit() != updatedData.getLowerLimit()) {
                existing.setLowerAlertSent(false);
            }
        }else {
            throw new RuntimeException("Doesnt match with the credentials");
        }
        existing.setUpperLimit(updatedData.getUpperLimit());
        existing.setLowerLimit(updatedData.getLowerLimit());
        
        return repository.save(existing);
    }
    
    @Transactional
    public Portfolio updateLimits(Long id, double upperLimit, double lowerLimit) {
        Portfolio existing = repository.findById(id).orElseThrow(() -> new RuntimeException("Holding not found"));
        
        Portfolio temp = new Portfolio();
        temp.setStockSymbol(existing.getStockSymbol());
        temp.setQuantity(existing.getQuantity());
        temp.setBuyPrice(existing.getBuyPrice());
        temp.setUpperLimit(upperLimit);
        temp.setLowerLimit(lowerLimit);
        validatePortfolio(temp);

        existing.setUpperLimit(upperLimit);
        existing.setLowerLimit(lowerLimit);
        existing.setUpperAlertSent(false);
        existing.setLowerAlertSent(false);
        return repository.save(existing);
    }

    @Transactional
    public void deletePortfolio(Long id) {
        repository.deleteById(id);
    }

    @Transactional
    public void deleteUserPortfolios(Long userId) {
        log.info("Deleting all portfolios for userId={}", userId);
        List<Portfolio> holdings = repository.findByUserId(userId);
        repository.deleteAll(holdings);
        log.info("Portfolios deleted successfully for userId={}", userId);
    }

    public List<MarketTickerResponse> getMarketTicker() {
        return marketDataClient.getLiveMarketTicker();
    }

    private void validatePortfolio(Portfolio p) {
        if (p.getQuantity() <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }
        if (p.getBuyPrice() <= 0) {
            throw new IllegalArgumentException("Buy price must be greater than zero.");
        }
        if (p.getUpperLimit() < 0) {
            throw new IllegalArgumentException("Upper limit percentage cannot be negative.");
        }
        if (p.getLowerLimit() < 0) {
            throw new IllegalArgumentException("Lower limit percentage cannot be negative.");
        }
        if (p.getLowerLimit() >= 100.0) {
            throw new IllegalArgumentException("Lower limit percentage must be strictly less than 100%.");
        }
    }
}
