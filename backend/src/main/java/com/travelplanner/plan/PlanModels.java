package com.travelplanner.plan;

import com.travelplanner.poi.PoiEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class PlanModels {

    private PlanModels() {
    }

    public record ItemRequest(
        Integer dayIndex,
        Long poiId,
        Integer transitMin,
        BigDecimal transitKm,
        BigDecimal transitCost,
        String note
    ) {
    }

    public record SavePlanRequest(
        String title,
        String city,
        LocalDate startDate,
        Integer days,
        Integer travelerCount,
        BigDecimal budget,
        String preference,
        List<ItemRequest> items
    ) {
    }

    public record AiGenerateRequest(
        String city,
        LocalDate startDate,
        Integer days,
        Integer travelerCount,
        BigDecimal budget,
        String preference
    ) {
    }

    public record ModifyDayRequest(Integer dayIndex, String message) {
    }

    public record ItemView(PlanItemEntity item, PoiEntity poi) {
    }

    public record PlanView(PlanEntity plan, List<ItemView> items) {
    }
}
