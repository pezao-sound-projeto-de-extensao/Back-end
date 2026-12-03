package sound.pezao.backend.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.cache.autoconfigure.CacheManagerCustomizer;
import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.LoggingCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import sound.pezao.backend.dto.categoriaDTO.CategoriaResponse;
import sound.pezao.backend.dto.unidadesDTO.UnidadeResponse;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    public static final String CATEGORIAS = "categorias";
    public static final String UNIDADES = "unidades";
    public static final String DASHBOARD = "dashboard";

    static final Duration TTL_PADRAO = Duration.ofMinutes(10);
    static final Duration TTL_DASHBOARD = Duration.ofSeconds(30);

    @Override
    public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler();
    }

    @Bean
    CacheManagerCustomizer<CaffeineCacheManager> caffeineCacheCustomizer() {
        return manager -> {
            manager.setCaffeine(Caffeine.newBuilder().expireAfterWrite(TTL_PADRAO).maximumSize(1_000));
            manager.registerCustomCache(DASHBOARD,
                    Caffeine.newBuilder().expireAfterWrite(TTL_DASHBOARD).maximumSize(10).build());
        };
    }

    @Bean
    RedisCacheManagerBuilderCustomizer redisCacheCustomizer() {
        GenericJacksonJsonRedisSerializer serializer = GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(BasicPolymorphicTypeValidator.builder()
                        .allowIfSubType("sound.pezao.backend.")
                        .allowIfSubType("java.util.")
                        .allowIfSubType("java.time.")
                        .build())
                .build();

        RedisCacheConfiguration padrao = RedisCacheConfiguration.defaultCacheConfig()
                .prefixCacheNameWith("stockflow:")
                .entryTtl(TTL_PADRAO)
                .serializeValuesWith(SerializationPair.fromSerializer(serializer));

        return builder -> builder
                .cacheDefaults(padrao)
                .withCacheConfiguration(DASHBOARD, padrao.entryTtl(TTL_DASHBOARD))
                .withCacheConfiguration(CATEGORIAS, padrao.serializeValuesWith(listaDe(CategoriaResponse.class)))
                .withCacheConfiguration(UNIDADES, padrao.serializeValuesWith(listaDe(UnidadeResponse.class)));
    }

    private static SerializationPair<List<?>> listaDe(Class<?> tipo) {
        JsonMapper mapper = JsonMapper.builder().build();
        return SerializationPair.fromSerializer(new JacksonJsonRedisSerializer<>(
                mapper, mapper.getTypeFactory().constructCollectionType(List.class, tipo)));
    }
}
