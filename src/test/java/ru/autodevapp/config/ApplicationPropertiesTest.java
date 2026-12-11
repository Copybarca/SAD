package ru.autodevapp.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationPropertiesTest {

    @Test
    void standardSpringEnvironmentVariablesConfigureDataSource() throws Exception {
        Properties properties = PropertiesLoaderUtils.loadProperties(
                new ClassPathResource("application.properties"));
        MutablePropertySources sources = new MutablePropertySources();
        sources.addFirst(new SystemEnvironmentPropertySource("testEnvironment", Map.of(
                "APP_PORT", "9191",
                "SPRING_DATASOURCE_URL", "jdbc:postgresql://db:5544/agent_history",
                "SPRING_DATASOURCE_USERNAME", "app_test",
                "SPRING_DATASOURCE_PASSWORD", "test-password")));
        sources.addLast(new PropertiesPropertySource("application", properties));
        PropertySourcesPropertyResolver resolver = new PropertySourcesPropertyResolver(sources);

        assertThat(resolver.getProperty("server.port")).isEqualTo("9191");
        assertThat(resolver.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://db:5544/agent_history");
        assertThat(resolver.getProperty("spring.datasource.username")).isEqualTo("app_test");
        assertThat(resolver.getProperty("spring.datasource.password")).isEqualTo("test-password");
    }
}
