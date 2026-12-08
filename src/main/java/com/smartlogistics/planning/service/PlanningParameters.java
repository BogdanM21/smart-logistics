package com.smartlogistics.planning.service;

import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("smart-logistics.planning")
public class PlanningParameters {
  @Min(0)
  @Max(3600)
  private int serviceTimeS = 600;

  public int getServiceTimeS() {
    return serviceTimeS;
  }

  public void setServiceTimeS(int serviceTimeS) {
    this.serviceTimeS = serviceTimeS;
  }
}
