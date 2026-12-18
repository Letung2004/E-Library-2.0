package com.example.elibrary.common.config;

import com.example.elibrary.common.constants.AppConstants;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        return new ConcurrentMapCacheManager(
                AppConstants.CACHE_DOCUMENTS,
                AppConstants.CACHE_CATEGORIES,
                AppConstants.CACHE_USERS,
                AppConstants.CACHE_DASHBOARD_STATS,
                AppConstants.CACHE_REPORTS);
    }
}
