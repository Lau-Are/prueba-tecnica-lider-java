package com.banco.productos.infrastructure.config;

import com.banco.productos.application.ProductoService;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
@EnableCaching
public class CacheConfig {

    /**
     * Caffeine en memoria. Se envuelve en TransactionAwareCacheManagerProxy para que la caché
     * solo se actualice si la transacción hace commit (si hay rollback, la caché no queda sucia).
     * El TTL es una red de seguridad; la actualización principal la hacen los @CachePut.
     */
    @Bean
    CacheManager cacheManager(@Value("${app.cache.ttl-minutos:10}") long ttlMinutos,
                              @Value("${app.cache.max-entradas:1000}") long maxEntradas) {
        CaffeineCacheManager manager = new CaffeineCacheManager(ProductoService.CACHE_PRODUCTOS);
        manager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(maxEntradas)
                .expireAfterWrite(Duration.ofMinutes(ttlMinutos))
                .recordStats());
        manager.setAllowNullValues(false);
        return new TransactionAwareCacheManagerProxy(manager);
    }
}
