package com.travelplanner.plan;

import com.travelplanner.ai.AiPlanService;
import com.travelplanner.common.AuthContext;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/plans")
public class PlanController {

    private final PlanService planService;
    private final AiPlanService aiPlanService;

    public PlanController(PlanService planService, AiPlanService aiPlanService) {
        this.planService = planService;
        this.aiPlanService = aiPlanService;
    }

    @PostMapping
    public PlanModels.PlanView create(@RequestBody PlanModels.SavePlanRequest request) {
        return planService.create(AuthContext.getUserId(), request);
    }

    @GetMapping
    public List<PlanEntity> list() {
        return planService.list(AuthContext.getUserId());
    }

    @GetMapping("/{id}")
    public PlanModels.PlanView get(@PathVariable Long id) {
        return planService.get(AuthContext.getUserId(), id);
    }

    @PutMapping("/{id}")
    public PlanModels.PlanView update(
        @PathVariable Long id,
        @RequestBody PlanModels.SavePlanRequest request
    ) {
        return planService.update(AuthContext.getUserId(), id, request);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        planService.delete(AuthContext.getUserId(), id);
        return Map.of("success", true, "message", "删除成功");
    }

    @PostMapping("/ai-generate")
    public PlanModels.PlanView aiGenerate(@RequestBody PlanModels.AiGenerateRequest request) {
        return aiPlanService.generate(AuthContext.getUserId(), request);
    }

    @PostMapping("/{id}/modify-day")
    public PlanModels.PlanView modifyDay(
        @PathVariable Long id,
        @RequestBody PlanModels.ModifyDayRequest request
    ) {
        return aiPlanService.modifyDay(AuthContext.getUserId(), id, request);
    }
}
