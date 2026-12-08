package com.smartlogistics.planning.service;

import com.smartlogistics.planning.dto.PlanResponse;
import com.smartlogistics.planning.engine.*;
import org.springframework.stereotype.Service;

/**
 * Deliberately no @Transactional: computation runs after snapshot commit and before draft
 * persistence.
 */
@Service
public class PlanningService {
  private final PlanningDataService data;
  private final GreedyPlanner planner;
  private final PlanValidator validator;

  public PlanningService(PlanningDataService data, GreedyPlanner planner, PlanValidator validator) {
    this.data = data;
    this.planner = planner;
    this.validator = validator;
  }

  public PlanResponse generate(Long dayId) {
    var input = data.loadSnapshot(dayId);
    var result = planner.generate(input);
    validator.validate(input, result);
    return data.persistDraft(input, result);
  }
}
