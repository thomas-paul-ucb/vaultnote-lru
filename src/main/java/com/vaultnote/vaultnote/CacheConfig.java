package com.vaultnote.vaultnote;

import com.vaultnote.cache.LRUCache;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CacheConfig {

    @Value("${notecache.capacity}")
    private int capacity;

    @Bean
    public LRUCache<Long, Note> noteCache() {
        return new LRUCache<>(capacity);
    }
}