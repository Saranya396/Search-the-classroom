package com.smartclassroom.finder;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class DatabaseConfiguration {
    @Bean
    @ConfigurationProperties("spring.datasource.hikari")
    HikariDataSource dataSource(Environment environment) {
        HikariDataSource dataSource = new HikariDataSource();
        String configuredUrl = environment.getRequiredProperty("spring.datasource.url");
        dataSource.setJdbcUrl(toJdbcUrl(configuredUrl));
        dataSource.setUsername(environment.getRequiredProperty("spring.datasource.username"));
        dataSource.setPassword(environment.getRequiredProperty("spring.datasource.password"));
        return dataSource;
    }

    private String toJdbcUrl(String configuredUrl) {
        if (configuredUrl.startsWith("jdbc:")) {
            return configuredUrl;
        }

        URI uri = URI.create(configuredUrl);
        String scheme = uri.getScheme();
        if (!"postgresql".equals(scheme) && !"postgres".equals(scheme)) {
            throw new IllegalArgumentException("DB_URL must be a JDBC URL or PostgreSQL URI");
        }
        if (uri.getHost() == null || uri.getRawPath() == null) {
            throw new IllegalArgumentException("DB_URL must include a PostgreSQL host and database name");
        }

        String port = uri.getPort() < 0 ? "" : ":" + uri.getPort();
        String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        return "jdbc:postgresql://" + uri.getHost() + port + uri.getRawPath() + query;
    }
}