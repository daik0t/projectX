package database.projectx.config;

import java.time.Duration;
import java.util.List;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import database.projectx.dto.TagDto;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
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

        return commonConfig(ttl)
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(jsonSerializer));
    }

    private RedisCacheConfiguration tags(Duration ttl) {
        ObjectMapper mapper = JsonMapper.shared();
        JavaType tagsListType = mapper.getTypeFactory().constructCollectionType(List.class, TagDto.class);
        JacksonJsonRedisSerializer<List<TagDto>> jsonSerializer =
                new JacksonJsonRedisSerializer<>(mapper, tagsListType);

        return commonConfig(ttl)
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(jsonSerializer));
    }

    private RedisCacheConfiguration commonConfig(Duration ttl) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .disableCachingNullValues()
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()));
    }

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory cf) {
        return RedisCacheManager.builder(cf)
                .cacheDefaults(base(Duration.ofMinutes(30)))
                .withCacheConfiguration("tags", tags(Duration.ofMinutes(30)))
                .withCacheConfiguration("userDetails", base(Duration.ofMinutes(30)))
                .build();
    }
}
