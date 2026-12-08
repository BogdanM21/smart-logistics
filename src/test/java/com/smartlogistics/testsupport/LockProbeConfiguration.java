package com.smartlogistics.testsupport;

import java.lang.reflect.*;
import java.sql.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/** Test-only observation at JDBC execution; does not acquire extra locks or change SQL. */
@org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
public class LockProbeConfiguration {
  @Bean
  static BeanPostProcessor observeActualLockStatements() {
    return new BeanPostProcessor() {
      @Override
      public Object postProcessAfterInitialization(Object bean, String name) {
        if (!(bean instanceof DataSource source)) return bean;
        return new DelegatingDataSource(source) {
          @Override
          public Connection getConnection() throws SQLException {
            return wrap(super.getConnection());
          }

          @Override
          public Connection getConnection(String u, String p) throws SQLException {
            return wrap(super.getConnection(u, p));
          }
        };
      }
    };
  }

  private static Connection wrap(Connection actual) {
    return (Connection)
        Proxy.newProxyInstance(
            Connection.class.getClassLoader(),
            new Class<?>[] {Connection.class},
            (proxy, method, args) -> {
              Object value = invoke(actual, method, args);
              if (method.getName().equals("prepareStatement")
                  && value instanceof PreparedStatement statement
                  && args[0] instanceof String sql) return wrapStatement(statement, sql);
              return value;
            });
  }

  private static PreparedStatement wrapStatement(PreparedStatement actual, String sql) {
    java.util.Map<Integer, Object> parameters = new java.util.HashMap<>();
    return (PreparedStatement)
        Proxy.newProxyInstance(
            PreparedStatement.class.getClassLoader(),
            new Class<?>[] {PreparedStatement.class},
            (proxy, method, args) -> {
              if (method.getName().startsWith("set")
                  && args != null
                  && args.length >= 2
                  && args[0] instanceof Integer index) parameters.put(index, args[1]);
              LockRace.Binding binding = LockRace.CURRENT.get();
              boolean lock =
                  method.getName().equals("executeQuery")
                      && binding != null
                      && binding.matches(sql, parameters);
              if (lock && !binding.first()) binding.probe().secondInLockQuery.set(true);
              try {
                Object value = invoke(actual, method, args);
                if (method.getName().equals("executeQuery"))
                  OptimisticReadProbe.afterQuery(sql, parameters);
                if (lock
                    && binding.first()
                    && binding.probe().captured.compareAndSet(false, true)) {
                  binding.probe().locked.countDown();
                  LockRace.await(binding.probe().release, "release first SQL lock");
                }
                return value;
              } finally {
                if (lock && !binding.first()) binding.probe().secondInLockQuery.set(false);
              }
            });
  }

  private static Object invoke(Object target, Method method, Object[] args) throws Throwable {
    try {
      return method.invoke(target, args);
    } catch (InvocationTargetException e) {
      throw e.getCause();
    }
  }
}
