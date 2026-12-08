package com.smartlogistics.config;

import java.util.Set;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/** Until authentication exists, no profile may expose the HTTP listener off loopback. */
public final class LocalOnlyEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    if (environment.getProperty(
        "spring.jackson.deserialization.accept-float-as-int", Boolean.class, false))
      throw new IllegalStateException(
          "JSON_CONTRACT: fractional numbers cannot be coerced into integral fields");
    requireLoopback(environment.getProperty("server.address", "127.0.0.1"));
    String management = environment.getProperty("management.server.address");
    if (management != null) requireLoopback(management);
    if (!"none"
        .equalsIgnoreCase(environment.getProperty("server.forward-headers-strategy", "none")))
      throw new IllegalStateException("LOCAL_MODE: forwarded headers must stay disabled");
  }

  private void requireLoopback(String address) {
    if (!Set.of("127.0.0.1", "::1").contains(address))
      throw new IllegalStateException(
          "LOCAL_MODE: listener must use literal 127.0.0.1 or ::1 until security is implemented");
  }
}
