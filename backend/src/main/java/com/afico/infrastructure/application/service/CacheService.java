package com.afico.infrastructure.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Servicio de ejemplo para usar Redis Cache
 * - Caché de configuraciones del sistema
 * - Caché de tasas de interés
 * - Caché de catálogos
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * Guarda un valor en caché con TTL personalizado
     */
    public void set(String key, Object value, long ttlMinutes) {
        try {
            redisTemplate.opsForValue().set(key, value, ttlMinutes, TimeUnit.MINUTES);
            log.info("Cached value for key: {} (TTL: {}min)", key, ttlMinutes);
        } catch (Exception e) {
            log.error("Error caching value: {}", e.getMessage());
        }
    }

    /**
     * Obtiene un valor del caché
     */
    public Object get(String key) {
        try {
            Object value = redisTemplate.opsForValue().get(key);
            if (value != null) {
                log.debug("Cache hit for key: {}", key);
            } else {
                log.debug("Cache miss for key: {}", key);
            }
            return value;
        } catch (Exception e) {
            log.error("Error getting cached value: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Elimina un valor del caché
     */
    public void delete(String key) {
        try {
            redisTemplate.delete(key);
            log.info("Deleted cache for key: {}", key);
        } catch (Exception e) {
            log.error("Error deleting cached value: {}", e.getMessage());
        }
    }

    /**
     * Limpia todo el caché
     */
    public void clearAll() {
        try {
            redisTemplate.getConnectionFactory().getConnection().flushAll();
            log.warn("All cache cleared");
        } catch (Exception e) {
            log.error("Error clearing cache: {}", e.getMessage());
        }
    }

    /**
     * Verifica si una key existe en caché
     */
    public boolean exists(String key) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (Exception e) {
            log.error("Error checking cache existence: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Obtiene el TTL restante de una key (en segundos)
     */
    public Long getTtl(String key) {
        try {
            return redisTemplate.getExpire(key, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("Error getting TTL: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Ejemplo: Caché de configuraciones del sistema
     * Usa @Cacheable para cachear automáticamente
     */
    @Cacheable(value = "systemConfig", key = "#configKey")
    public String getSystemConfig(String configKey) {
        log.info("Fetching system config from database (cache miss): {}", configKey);
        // Aquí iría la lógica para obtener del DB
        // Por ahora retorna un valor de ejemplo
        return switch (configKey) {
            case "interest_rate" -> "15.5";
            case "max_loan_amount" -> "50000";
            case "default_loan_term_days" -> "365";
            default -> "unknown";
        };
    }

    /**
     * Invalida el caché de configuraciones
     */
    @CacheEvict(value = "systemConfig", allEntries = true)
    public void invalidateSystemConfig() {
        log.info("System config cache invalidated");
    }

    /**
     * Caché de datos de usuario (ejemplo con Map)
     */
    public void cacheUserData(String userId, Map<String, Object> userData) {
        String key = "user:data:" + userId;
        set(key, userData, 30); // 30 minutos
    }

    /**
     * Obtiene datos de usuario del caché
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getUserData(String userId) {
        String key = "user:data:" + userId;
        return (Map<String, Object>) get(key);
    }
}
