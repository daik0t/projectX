package database.projectx.integration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import database.projectx.model.PasswordCredentials;
import database.projectx.model.Tags;
import database.projectx.model.User;
import database.projectx.model.UserEmails;
import database.projectx.model.VideoTag;
import database.projectx.model.Videos;
import database.projectx.repository.OAuthAccountsRepository;
import database.projectx.repository.PasswordCredentialsRepository;
import database.projectx.repository.TagsRepository;
import database.projectx.repository.UserEmailsRepository;
import database.projectx.repository.UserRepository;
import database.projectx.repository.VerificationTokenRepository;
import database.projectx.repository.VideoTagRepository;
import database.projectx.repository.VideosRepository;
import database.projectx.security.CustomUserDetails;
import database.projectx.service.JWTService;
import database.projectx.service.PasswordResetService;

/**
 * Общая инфраструктура интеграционных тестов.
 *
 * <p>Тесты поднимают реальный Spring-контекст (все бины, security-фильтры, JPA, H2)
 * и ходят в HTTP-эндпоинты через MockMvc. В отличие от юнит-тестов здесь нет моков:
 * запрос проходит полную цепочку фильтров, контроллер, сервис и слой БД.</p>
 *
 * <p>Тесты НЕ оборачиваются в {@code @Transactional}: каждый HTTP-запрос должен
 * выполняться в своей транзакции, как в проде. Иначе легко «пропустить» баг вида
 * «изменение не сохранилось» из-за общего тестового EntityManager. Изоляция
 * обеспечивается очисткой таблиц в {@link #cleanDatabase()} перед каждым тестом.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(IntegrationTestBase.TestCacheConfig.class)
public abstract class IntegrationTestBase {

    protected static final String RAW_PASSWORD = "password123";
    protected static final String NEW_PASSWORD = "newpassword456";

    /** Тот же секрет, что в src/test/resources/application.properties (jwt.secret). */
    protected static final String JWT_SECRET = "dGVzdC1zZWNyZXQta2V5LWZvci10ZXN0aW5nLW9ubHktMzJieXRlcw==";

    private static final PasswordEncoder SEED_ENCODER = new BCryptPasswordEncoder(12);
    private static final String SEEDED_PASSWORD_HASH = SEED_ENCODER.encode(RAW_PASSWORD);

    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final AtomicInteger IP_SEQUENCE = new AtomicInteger();

    @Autowired
    protected MockMvc mockMvc;

    /**
     * В проекте нет автоконфигурированного бина ObjectMapper (в существующих тестах
     * он тоже создаётся вручную), поэтому используем собственный экземпляр.
     */
    protected final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @Autowired
    protected JWTService jwtService;

    @Autowired
    protected PasswordResetService passwordResetService;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected UserEmailsRepository userEmailsRepository;

    @Autowired
    protected PasswordCredentialsRepository passwordCredentialsRepository;

    @Autowired
    protected OAuthAccountsRepository oauthAccountsRepository;

    /**
     * В интеграционных тестах не должно быть реальных SMTP-вызовов:
     * заглушка JavaMailSender принимает письма, а createMimeMessage возвращает
     * настоящий MimeMessage, чтобы EmailService мог заполнить его.
     */
    @MockitoBean
    protected JavaMailSender mailSender;

    /**
     * Redis в тестах подменяется stateful-моком: токены хранятся в памяти,
     * а TTL учитывается при чтении/удалении.
     */
    @MockitoBean
    protected StringRedisTemplate stringRedisTemplate;

    protected ValueOperations<String, String> valueOperations;

    protected final Map<String, RedisEntry> redisEntries = new ConcurrentHashMap<>();

    @Autowired
    protected TagsRepository tagsRepository;

    @Autowired
    protected VideosRepository videosRepository;

    @Autowired
    protected VideoTagRepository videoTagRepository;

    /**
     * Очищает все таблицы в порядке, безопасном для внешних ключей.
     * Выполняется перед каждым тестом, потому что контекст (и H2) переиспользуется.
     */
    @BeforeEach
    void cleanDatabase() {
        setUpInMemoryRedis();
        when(mailSender.createMimeMessage()).thenAnswer(invocation ->
                new MimeMessage(Session.getInstance(new Properties())));

        videoTagRepository.deleteAll();
        videosRepository.deleteAll();
        tagsRepository.deleteAll();
        oauthAccountsRepository.deleteAll();
        passwordCredentialsRepository.deleteAll();
        userEmailsRepository.deleteAll();
        userRepository.deleteAll();
    }

    private void setUpInMemoryRedis() {
        redisEntries.clear();
        valueOperations = mock(ValueOperations.class);
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);

        when(valueOperations.get(any())).thenAnswer(invocation ->
                readRedisEntry(invocation.getArgument(0)));

        when(valueOperations.getAndDelete(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            RedisEntry entry = redisEntries.remove(key);
            if (entry == null) {
                return null;
            }
            if (entry.expiresAt() != null && !Instant.now().isBefore(entry.expiresAt())) {
                return null;
            }
            return entry.value();
        });

        doAnswer(invocation -> {
            String key = invocation.getArgument(0);
            String value = invocation.getArgument(1);
            Duration ttl = invocation.getArgument(2);
            redisEntries.put(key, new RedisEntry(value, ttl == null ? null : Instant.now().plus(ttl)));
            return null;
        }).when(valueOperations).set(anyString(), anyString(), any(Duration.class));

        when(stringRedisTemplate.delete(anyString())).thenAnswer(invocation ->
                redisEntries.remove(invocation.getArgument(0)) != null);
    }

    private String readRedisEntry(String key) {
        RedisEntry entry = redisEntries.get(key);
        if (entry == null) {
            return null;
        }
        if (entry.expiresAt() != null && !Instant.now().isBefore(entry.expiresAt())) {
            redisEntries.remove(key);
            return null;
        }
        return entry.value();
    }

    protected RedisEntry redisEntry(String key) {
        return redisEntries.get(key);
    }

    protected long redisEntryCount(String keyPrefix) {
        return redisEntries.keySet().stream().filter(key -> key.startsWith(keyPrefix)).count();
    }

    protected void putRedisEntry(String key, String value, Duration ttl) {
        redisEntries.put(key, new RedisEntry(value, ttl == null ? null : Instant.now().plus(ttl)));
    }

    protected record RedisEntry(String value, Instant expiresAt) {
    }

    // ---------------------------------------------------------------------
    // Генераторы уникальных значений
    // ---------------------------------------------------------------------

    protected static int nextSequence() {
        return SEQUENCE.incrementAndGet();
    }

    protected static String uniqueName(String prefix) {
        return prefix + nextSequence();
    }

    protected static String uniqueEmail(String prefix) {
        return prefix + nextSequence() + "@test.local";
    }

    /**
     * Каждый запрос получает свой IP, чтобы тесты не упирались в RateLimitFilter
     * (лимит 5 запросов в минуту на IP для /api/auth/**).
     */
    protected static String nextIp() {
        int n = IP_SEQUENCE.incrementAndGet();
        return "198.51." + ((n / 250) % 250 + 1) + "." + (n % 250 + 1);
    }

    protected static RequestPostProcessor remoteAddr(String clientIp) {
        return request -> {
            request.setRemoteAddr(clientIp);
            return request;
        };
    }

    // ---------------------------------------------------------------------
    // Подготовка данных (в обход HTTP, чтобы не тратить лимит запросов)
    // ---------------------------------------------------------------------

    protected User seedVerifiedUser() {
        return seedUser(uniqueName("user"), uniqueEmail("user"), true);
    }

    protected User seedUser(String displayName, String email, boolean emailVerified) {
        User user = seedUserWithEmail(displayName, email, emailVerified);

        PasswordCredentials credentials = new PasswordCredentials();
        credentials.setUser(user);
        credentials.setPasswordHash(SEEDED_PASSWORD_HASH);
        passwordCredentialsRepository.save(credentials);

        return user;
    }

    /** Пользователь без пароля — например, созданный через OAuth. */
    protected User seedUserWithoutCredentials() {
        return seedUserWithEmail(uniqueName("oauth"), uniqueEmail("oauth"), true);
    }

    private User seedUserWithEmail(String displayName, String email, boolean emailVerified) {
        User user = new User();
        user.setDisplayName(displayName);
        user = userRepository.save(user);

        UserEmails userEmail = new UserEmails();
        userEmail.setUser(user);
        userEmail.setEmail(email);
        userEmail.setIsVerified(emailVerified);
        userEmailsRepository.save(userEmail);

        return user;
    }

    protected Tags seedTag(User owner, String name) {
        Tags tag = new Tags();
        tag.setUser(owner);
        tag.setName(name);
        return tagsRepository.save(tag);
    }

    protected Videos seedVideo(User owner, String url, Tags... tags) {
        Videos video = new Videos();
        video.setUser(owner);
        video.setUrl(url);
        video = videosRepository.save(video);

        for (Tags tag : tags) {
            VideoTag link = new VideoTag();
            link.setVideo(video);
            link.setTag(tag);
            videoTagRepository.save(link);
        }

        return video;
    }

    // ---------------------------------------------------------------------
    // Токены и логин
    // ---------------------------------------------------------------------

    protected String tokenFor(User user) {
        return jwtService.generateToken(CustomUserDetails.from(user, null, null, true));
    }

    protected String emailOf(User user) {
        return userEmailsRepository.findByUserId(user.getId())
                .map(UserEmails::getEmail)
                .orElseThrow(() -> new IllegalStateException("email not found for user " + user.getId()));
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    protected String loginToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(jsonPost("/api/auth/login", Map.of("email", email, "password", password)))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).path("accessToken").asText();
    }

    // ---------------------------------------------------------------------
    // HTTP-хелперы (по умолчанию у каждого запроса свой IP)
    // ---------------------------------------------------------------------

    protected MockHttpServletRequestBuilder getJson(String path) {
        return getJson(path, nextIp());
    }

    protected MockHttpServletRequestBuilder getJson(String path, String clientIp) {
        return get(path).accept(MediaType.APPLICATION_JSON).with(remoteAddr(clientIp));
    }

    protected MockHttpServletRequestBuilder deleteJson(String path) {
        return delete(path).accept(MediaType.APPLICATION_JSON).with(remoteAddr(nextIp()));
    }

    protected MockHttpServletRequestBuilder jsonPost(String path, Object body) {
        return jsonPost(path, body, nextIp());
    }

    protected MockHttpServletRequestBuilder jsonPost(String path, Object body, String clientIp) {
        return post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(toJson(body))
                .with(remoteAddr(clientIp));
    }

    protected MockHttpServletRequestBuilder jsonPut(String path, Object body) {
        return put(path)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(toJson(body))
                .with(remoteAddr(nextIp()));
    }

    // ---------------------------------------------------------------------
    // Разбор ответов
    // ---------------------------------------------------------------------

    protected String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    protected String bodyOf(MvcResult result) {
        try {
            return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("cannot read response body", ex);
        }
    }

    protected JsonNode json(MvcResult result) {
        try {
            return objectMapper.readTree(bodyOf(result));
        } catch (JsonProcessingException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @TestConfiguration
    static class TestCacheConfig {

        @Bean
        @Primary
        CacheManager testCacheManager() {
            return new NoOpCacheManager();
        }
    }
}
