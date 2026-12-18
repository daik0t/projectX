package database.projectx.service;

import java.time.Duration;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service 
public class TokenStorageService {
    private final StringRedisTemplate redis;

    public TokenStorageService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public String consume(String prefix, String hash){
        String ownerId = redis.opsForValue().getAndDelete(tokenKey(prefix, hash));
        if (ownerId != null) {
            redis.delete(ownerKey(prefix, ownerId));
        }
        return ownerId;
    }

    public void saveForOwner(String prefix, String hash, String ownerId, Duration ttl){
        String ownerKey = ownerKey(prefix, ownerId);
        String oldHash = redis.opsForValue().get(ownerKey);
        if (oldHash != null) {
            redis.delete(tokenKey(prefix, oldHash));
        }
        redis.opsForValue().set(tokenKey(prefix, hash), ownerId, ttl);
        redis.opsForValue().set(ownerKey, hash, ttl);
    }

    private String tokenKey(String prefix, String hash){
        return prefix + ":token:" + hash;
    }

    private String ownerKey(String prefix, String ownerId){
        return prefix + ":owner:" + ownerId;
    }
}

