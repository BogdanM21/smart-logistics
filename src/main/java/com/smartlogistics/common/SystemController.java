package com.smartlogistics.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SystemController {

  @GetMapping("/api/v1/info")
  public String getInfo() {
    return "Smart Logistics";
  }
}
