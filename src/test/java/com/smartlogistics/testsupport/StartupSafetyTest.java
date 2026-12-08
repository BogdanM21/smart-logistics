package com.smartlogistics.testsupport;

import static org.junit.jupiter.api.Assertions.*;

import com.smartlogistics.config.LocalOnlyEnvironmentPostProcessor;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.*;
import org.springframework.mock.env.MockEnvironment;

class StartupSafetyTest {
  @Test
  void localOnlyRejectsListenerAndProxyOverrides() {
    var processor = new LocalOnlyEnvironmentPostProcessor();
    for (String address : new String[] {"0.0.0.0", "::", "192.168.1.2", "localhost"})
      assertThrows(
          IllegalStateException.class,
          () ->
              processor.postProcessEnvironment(
                  new MockEnvironment().withProperty("server.address", address),
                  new SpringApplication()));
    assertDoesNotThrow(
        () ->
            processor.postProcessEnvironment(
                new MockEnvironment().withProperty("server.address", "127.0.0.1"),
                new SpringApplication()));
    assertDoesNotThrow(
        () ->
            processor.postProcessEnvironment(
                new MockEnvironment().withProperty("server.address", "::1"),
                new SpringApplication()));
    assertThrows(
        IllegalStateException.class,
        () ->
            processor.postProcessEnvironment(
                new MockEnvironment().withProperty("server.forward-headers-strategy", "framework"),
                new SpringApplication()));
    assertThrows(
        IllegalStateException.class,
        () ->
            processor.postProcessEnvironment(
                new MockEnvironment()
                    .withProperty("spring.jackson.deserialization.accept-float-as-int", "true"),
                new SpringApplication()));
  }

  @Test
  void wrongDatabaseIsRejectedBeforeAnyDataSourceBeanCanExist() {
    Probe.connections.set(0);
    RuntimeException ex =
        assertThrows(
            RuntimeException.class,
            () ->
                new SpringApplicationBuilder(Probe.class)
                    .web(WebApplicationType.NONE)
                    .profiles("test")
                    .run(
                        "--spring.datasource.url=jdbc:mysql://127.0.0.1:3306/disposable_guard_control",
                        "--spring.datasource.username=smart_logistics_test_user",
                        "--spring.main.banner-mode=off"));
    StringBuilder causes = new StringBuilder();
    for (Throwable t = ex; t != null; t = t.getCause()) causes.append(t.getMessage());
    assertTrue(causes.toString().contains("TEST_DATABASE_GUARD"));
    assertEquals(0, Probe.connections.get());
  }

  @Test
  void guardRejectsAlternateFlywayCatalogAndUserBypasses() {
    var processor = new TestDatabaseSafetyPostProcessor();
    for (String key : new String[] {"spring.flyway.url", "spring.datasource.hikari.jdbc-url"}) {
      var environment =
          safe().withProperty(key, "jdbc:mysql://localhost:3306/disposable_guard_control");
      assertThrows(
          IllegalStateException.class,
          () -> processor.postProcessEnvironment(environment, new SpringApplication()));
    }
    for (String key :
        new String[] {
          "spring.datasource.username", "spring.flyway.user", "spring.datasource.hikari.username"
        })
      assertThrows(
          IllegalStateException.class,
          () ->
              processor.postProcessEnvironment(
                  safe().withProperty(key, "root"), new SpringApplication()));
    assertThrows(
        IllegalStateException.class,
        () ->
            processor.postProcessEnvironment(
                safe()
                    .withProperty(
                        "spring.datasource.url",
                        "jdbc:mysql://localhost:3306/smart_logistics_test?sessionVariables=sql_mode=''"),
                new SpringApplication()));
    assertDoesNotThrow(() -> processor.postProcessEnvironment(safe(), new SpringApplication()));
  }

  private MockEnvironment safe() {
    var e =
        new MockEnvironment()
            .withProperty(
                "spring.datasource.url", "jdbc:mysql://localhost:3306/smart_logistics_test")
            .withProperty("spring.datasource.username", "smart_logistics_test_user");
    e.setActiveProfiles("test");
    return e;
  }

  @org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
  static class Probe {
    static final AtomicInteger connections = new AtomicInteger();

    @Bean
    DataSource dataSource() {
      connections.incrementAndGet();
      throw new AssertionError("DataSource must never be initialized");
    }
  }
}
