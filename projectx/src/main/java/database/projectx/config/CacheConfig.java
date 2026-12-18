package database.projectx.config;

import java.time.Duration;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.jsontype.PolymorphicTypeValidator;

@Configuration 
@EnableCaching 
public class CacheConfig {
    
    private RedisCacheConfiguration base(Duration ttl) {
        PolymorphicTypeValidator validator = BasicPolymorphicTypeValidator.builder()
        .allowIfSubType("database.projectx.dto.")
        .allowIfSubType("database.projectx.service.cache.")
        .allowIfSubType("java.util.")
        .build();

        GenericJacksonJsonRedisSerializer jsonSerializer =
            GenericJacksonJsonRedisSerializer.builder()
                    .enableDefaultTyping(validator)
                    .build();

        return RedisCacheConfiguration.defaultCacheConfig()
        .entryTtl(ttl)
        .disableCachingNullValues()
        .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
        .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(jsonSerializer));
    }

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory cf){
        return RedisCacheManager.builder(cf)
        .cacheDefaults(base(Duration.ofMinutes(30)))
        .withCacheConfiguration("tags", base(Duration.ofMinutes(30)))
        .withCacheConfiguration("userDetails", base(Duration.ofMinutes(30)))
        .build();
    }
}
