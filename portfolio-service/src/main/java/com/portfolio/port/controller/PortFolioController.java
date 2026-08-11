package com.portfolio.port.controller;

import com.portfolio.port.dto.PortfolioDetailResponse;
import com.portfolio.port.dto.PortFolioSummary;
import com.portfolio.port.dto.response.ApiResponse;
import com.portfolio.port.dto.response.MarketTickerResponse;
import com.portfolio.port.entities.Portfolio;
import com.portfolio.port.service.PortFolioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping
@RequiredArgsConstructor
@Slf4j
public class PortFolioController {

    private final PortFolioService service;

    @GetMapping("/portfolio/{userId}/summary")
    public ResponseEntity<PortFolioSummary> getPortfolioSummary(@PathVariable Long userId) {
        log.info("[API] GET /portfolio/{}/summary", userId);
        return ResponseEntity.ok(service.getPortfolio(userId));
    }

    @GetMapping("/portfolio/{userId}")
    public ResponseEntity<PortfolioDetailResponse> getPortfolioDetail(@PathVariable Long userId) {
        log.info("[API] GET /portfolio/{}", userId);
        return ResponseEntity.ok(service.getPortfolioDetail(userId));
    }

    @PostMapping("/portfolio/add")
    public ResponseEntity<Portfolio> savePortfolio(@RequestBody Portfolio p) {
        log.info("[API] POST /portfolio/add for user: {}", p.getUserId());
        return ResponseEntity.ok(service.savePortfolio(p));
    }

    @PostMapping(value = "/portfolio/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<Portfolio>> saveBulkPortfolios(
            @RequestParam("file") MultipartFile file,
            @RequestParam("userId") Long userId) {
        log.info("[API] POST /portfolio/bulk for user: {}", userId);
        return ResponseEntity.ok(service.saveBulkFromExcel(file, userId));
    }

    @PutMapping("/portfolio/{id}")
    public ResponseEntity<Portfolio> updatePortfolio(@PathVariable Long id, @RequestBody Portfolio p) {
        log.info("[API] PUT /portfolio/{}", id);
        return ResponseEntity.ok(service.updatePortfolio(id, p));
    }

    @PutMapping("/portfolio/{id}/threshold")
    public ResponseEntity<Portfolio> updateThreshold(@PathVariable Long id, 
                                                     @RequestParam double upperLimit, 
                                                     @RequestParam double lowerLimit) {
        log.info("[API] PUT /portfolio/{}/threshold", id);
        return ResponseEntity.ok(service.updateLimits(id, upperLimit, lowerLimit));
    }

    @DeleteMapping("/portfolio/{id}")
    public ResponseEntity<Void> deletePortfolio(@PathVariable Long id) {
        log.info("[API] DELETE /portfolio/{}", id);
        service.deletePortfolio(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/portfolio/user/{userId}")
    public ResponseEntity<Void> deleteUserPortfolios(@PathVariable Long userId) {
        log.info("[API INTERNAL] DELETE /portfolio/user/{}", userId);
        service.deleteUserPortfolios(userId);
        return ResponseEntity.noContent().build();
    }

    // Support both paths to be fully compatible with frontend/tests
    @GetMapping({"/portfolio/market-ticker", "/api/home/market-ticker"})
    public ResponseEntity<ApiResponse<List<MarketTickerResponse>>> getMarketTicker() {
        log.info("[API] GET market ticker");
        List<MarketTickerResponse> ticker = service.getMarketTicker();
        return ResponseEntity.ok(ApiResponse.success("Market ticker fetched", ticker));
    }
}
