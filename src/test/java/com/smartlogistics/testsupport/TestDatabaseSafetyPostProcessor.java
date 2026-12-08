package com.smartlogistics.testsupport;

import java.net.URI;
import java.util.*;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/** Runs from the test classpath before bean creation, DataSource, Hibernate and Flyway. */
public final class TestDatabaseSafetyPostProcessor implements EnvironmentPostProcessor, Ordered {
  public static final String SCHEMA = "smart_logistics_test";
  public static final String USER = "smart_logistics_test_user";

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }

  @Override
  public void postProcessEnvironment(ConfigurableEnvironment e, SpringApplication application) {
    if (!Arrays.asList(e.getActiveProfiles()).contains("test")) fail();
    checkUrl(e.getProperty("spring.datasource.url"));
    for (String key : List.of("spring.flyway.url", "spring.datasource.hikari.jdbc-url")) {
      String value = e.getProperty(key);
      if (value != null) checkUrl(value);
    }
    if (!USER.equals(e.getProperty("spring.datasource.username"))) fail();
    String hikariUser = e.getProperty("spring.datasource.hikari.username");
    if (hikariUser != null && !USER.equals(hikariUser)) fail();
    if (e.getProperty("spring.datasource.hikari.data-source-class-name") != null
        || e.getProperty("spring.flyway.init-sqls") != null) fail();
    for (var source : e.getPropertySources())
      if (source instanceof org.springframework.core.env.EnumerablePropertySource<?> enumerable)
        for (String key : enumerable.getPropertyNames())
          if (key.replaceAll("[^A-Za-z0-9]", "")
              .toLowerCase(java.util.Locale.ROOT)
              .startsWith("springdatasourcehikaridatasourceproperties")) fail();
    String flywayUser = e.getProperty("spring.flyway.user");
    if (flywayUser != null && !USER.equals(flywayUser)) fail();
    if (e.getProperty("spring.datasource.jndi-name") != null
        || e.getProperty("spring.datasource.hikari.connection-init-sql") != null) fail();
    for (String key :
        List.of(
            "spring.flyway.schemas",
            "spring.flyway.default-schema",
            "spring.datasource.hikari.catalog")) {
      String value = e.getProperty(key);
      if (value != null && !SCHEMA.equals(value)) fail();
    }
  }

  public static void checkUrl(String url) {
    try {
      if (url == null || !url.startsWith("jdbc:mysql://")) fail();
      URI uri = URI.create(url.substring(5));
      if (uri.getHost() == null
          || uri.getRawUserInfo() != null
          || uri.getRawFragment() != null
          || !("/" + SCHEMA).equals(uri.getRawPath())) fail();
      Set<String> allowed =
          Set.of(
              "useSSL",
              "sslMode",
              "allowPublicKeyRetrieval",
              "serverTimezone",
              "connectionTimeZone",
              "characterEncoding");
      if (uri.getRawQuery() != null)
        for (String pair : uri.getRawQuery().split("&")) {
          if (!allowed.contains(pair.split("=", 2)[0])) fail();
        }
    } catch (IllegalArgumentException exception) {
      fail();
    }
  }

  private static void fail() {
    throw new IllegalStateException(
        "TEST_DATABASE_GUARD: test profile, dedicated test user and exact smart_logistics_test URL"
            + " required before initialization");
  }
}
