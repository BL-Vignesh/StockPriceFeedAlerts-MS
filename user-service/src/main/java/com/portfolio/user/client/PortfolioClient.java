package com.portfolio.user.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "portfolio-service")
public interface PortfolioClient {

    @DeleteMapping("/portfolio/user/{userId}")
    void deleteUserPortfolios(
            @PathVariable("userId") Long userId,
            @RequestHeader("Authorization") String token
    );
}
