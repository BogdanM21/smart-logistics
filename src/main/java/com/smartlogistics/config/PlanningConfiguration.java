package com.smartlogistics.config;

import com.smartlogistics.planning.engine.*;
import com.smartlogistics.planning.service.PlanningParameters;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.*;

@Configuration
@EnableConfigurationProperties(PlanningParameters.class)
public class PlanningConfiguration {
  @Bean
  public GreedyPlanner greedyPlanner() {
    return new GreedyPlanner();
  }

  @Bean
  public PlanValidator planValidator() {
    return new PlanValidator();
  }
}
