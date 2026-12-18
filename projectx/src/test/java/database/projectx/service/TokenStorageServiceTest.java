package database.projectx.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenStorageServiceTest {

    private static final String PREFIX = "pwd_reset";
    private static final Duration TTL = Duration.ofMinutes(15);

    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOperations;

    @InjectMocks private TokenStorageService tokenStorageService;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void saveForOwner_whenNoPreviousToken_shouldStoreTokenAndOwnerWithTtl() {
        tokenStorageService.saveForOwner(PREFIX, "hash", "1", TTL);

        verify(valueOperations).set(PREFIX + ":token:hash", "1", TTL);
        verify(valueOperations).set(PREFIX + ":owner:1", "hash", TTL);
        verify(redis, never()).delete(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void saveForOwner_whenPreviousTokenExists_shouldRemovePreviousToken() {
        when(valueOperations.get(PREFIX + ":owner:1")).thenReturn("oldHash");

        tokenStorageService.saveForOwner(PREFIX, "newHash", "1", TTL);

        verify(redis).delete(PREFIX + ":token:oldHash");
        verify(valueOperations).set(PREFIX + ":token:newHash", "1", TTL);
        verify(valueOperations).set(PREFIX + ":owner:1", "newHash", TTL);
    }

    @Test
    void consume_whenTokenExists_shouldReturnOwnerAndDeleteOwnerKey() {
        when(valueOperations.getAndDelete(PREFIX + ":token:hash")).thenReturn("1");

        String ownerId = tokenStorageService.consume(PREFIX, "hash");

        assertThat(ownerId).isEqualTo("1");
        verify(redis).delete(PREFIX + ":owner:1");
    }

    @Test
    void consume_whenTokenMissing_shouldReturnNullAndNotDeleteOwner() {
        when(valueOperations.getAndDelete(PREFIX + ":token:hash")).thenReturn(null);

        String ownerId = tokenStorageService.consume(PREFIX, "hash");

        assertThat(ownerId).isNull();
        verify(redis, never()).delete(org.mockito.ArgumentMatchers.anyString());
    }
}
