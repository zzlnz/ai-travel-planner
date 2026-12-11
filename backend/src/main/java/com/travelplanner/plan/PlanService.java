package com.travelplanner.plan;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.travelplanner.common.ApiException;
import com.travelplanner.poi.PoiEntity;
import com.travelplanner.poi.PoiService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PlanService {

    private final PlanMapper planMapper;
    private final PlanItemMapper planItemMapper;
    private final PoiService poiService;

    public PlanService(PlanMapper planMapper, PlanItemMapper planItemMapper, PoiService poiService) {
        this.planMapper = planMapper;
        this.planItemMapper = planItemMapper;
        this.poiService = poiService;
    }

    @Transactional
    public PlanModels.PlanView create(Long userId, PlanModels.SavePlanRequest request) {
        PlanEntity plan = applyRequest(new PlanEntity(), userId, request);
        List<PlanItemEntity> items = buildManualItems(plan, request.items());
        return savePlan(plan, items);
    }

    @Transactional
    public PlanModels.PlanView update(Long userId, Long planId, PlanModels.SavePlanRequest request) {
        PlanEntity plan = requireOwned(userId, planId);
        applyRequest(plan, userId, request);
        planItemMapper.delete(new QueryWrapper<PlanItemEntity>().eq("plan_id", planId));
        List<PlanItemEntity> items = buildManualItems(plan, request.items());
        insertItems(planId, items);
        plan.setTotalCost(totalCost(planId));
        plan.setUpdatedAt(LocalDateTime.now());
        planMapper.updateById(plan);
        return get(userId, planId);
    }

    public List<PlanEntity> list(Long userId) {
        return planMapper.selectList(new QueryWrapper<PlanEntity>()
            .eq("user_id", userId)
            .orderByDesc("id"));
    }

    public PlanModels.PlanView get(Long userId, Long planId) {
        PlanEntity plan = requireOwned(userId, planId);
        List<PlanItemEntity> items = planItemMapper.selectList(new QueryWrapper<PlanItemEntity>()
            .eq("plan_id", planId)
            .orderByAsc("day_index", "sort_order"));
        List<PlanModels.ItemView> views = items.stream()
            .map(item -> new PlanModels.ItemView(item, poiService.get(item.getPoiId())))
            .toList();
        return new PlanModels.PlanView(plan, views);
    }

    @Transactional
    public void delete(Long userId, Long planId) {
        requireOwned(userId, planId);
        planItemMapper.delete(new QueryWrapper<PlanItemEntity>().eq("plan_id", planId));
        planMapper.deleteById(planId);
    }

    @Transactional
    public PlanModels.PlanView saveGenerated(PlanEntity plan, List<PlanItemEntity> items) {
        return savePlan(plan, items);
    }

    @Transactional
    public PlanModels.PlanView replaceDay(Long userId, Long planId, int dayIndex, List<PlanItemEntity> newItems) {
        PlanEntity plan = requireOwned(userId, planId);
        if (dayIndex < 1 || dayIndex > plan.getDays()) {
            throw new ApiException(400, "dayIndex超出行程天数");
        }
        planItemMapper.delete(new QueryWrapper<PlanItemEntity>()
            .eq("plan_id", planId)
            .eq("day_index", dayIndex));
        insertItems(planId, newItems);
        plan.setTotalCost(totalCost(planId));
        plan.setUpdatedAt(LocalDateTime.now());
        planMapper.updateById(plan);
        return get(userId, planId);
    }

    public PlanEntity requireOwned(Long userId, Long planId) {
        PlanEntity plan = planMapper.selectById(planId);
        if (plan == null || !plan.getUserId().equals(userId)) {
            throw new ApiException(404, "行程不存在");
        }
        return plan;
    }

    public static BigDecimal itemCost(PoiEntity poi, int travelerCount) {
        if ("HOTEL".equalsIgnoreCase(poi.getCategory())) {
            int rooms = (travelerCount + 1) / 2;
            return poi.getPrice().multiply(BigDecimal.valueOf(rooms));
        }
        return poi.getPrice().multiply(BigDecimal.valueOf(travelerCount));
    }

    private PlanModels.PlanView savePlan(PlanEntity plan, List<PlanItemEntity> items) {
        plan.setTotalCost(BigDecimal.ZERO);
        planMapper.insert(plan);
        insertItems(plan.getId(), items);
        plan.setTotalCost(items.stream()
            .map(item -> item.getItemCost().add(item.getTransitCost()))
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP));
        plan.setUpdatedAt(LocalDateTime.now());
        planMapper.updateById(plan);
        return get(plan.getUserId(), plan.getId());
    }

    private void insertItems(Long planId, List<PlanItemEntity> items) {
        for (PlanItemEntity item : items) {
            item.setId(null);
            item.setPlanId(planId);
            planItemMapper.insert(item);
        }
    }

    private BigDecimal totalCost(Long planId) {
        return planItemMapper.selectList(new QueryWrapper<PlanItemEntity>().eq("plan_id", planId)).stream()
            .map(item -> item.getItemCost().add(item.getTransitCost()))
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private PlanEntity applyRequest(PlanEntity plan, Long userId, PlanModels.SavePlanRequest request) {
        if (request == null || !StringUtils.hasText(request.city()) || request.startDate() == null) {
            throw new ApiException(400, "城市和开始日期不能为空");
        }
        if (request.days() == null || request.days() < 1 || request.days() > 7) {
            throw new ApiException(400, "行程天数需为1到7天");
        }
        if (request.travelerCount() == null || request.travelerCount() < 1 || request.travelerCount() > 20) {
            throw new ApiException(400, "出行人数需为1到20人");
        }
        if (request.budget() == null || request.budget().compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(400, "预算不能为负数");
        }
        if (poiService.list(request.city(), null, null).isEmpty()) {
            throw new ApiException(400, "该城市暂无POI数据");
        }

        plan.setUserId(userId);
        plan.setTitle(StringUtils.hasText(request.title()) ? request.title().trim() : request.city() + "行程");
        plan.setCity(request.city().trim());
        plan.setStartDate(request.startDate());
        plan.setDays(request.days());
        plan.setTravelerCount(request.travelerCount());
        plan.setBudget(request.budget());
        plan.setPreference(request.preference());
        return plan;
    }

    private List<PlanItemEntity> buildManualItems(PlanEntity plan, List<PlanModels.ItemRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new ApiException(400, "行程至少需要一个POI");
        }

        List<PlanModels.ItemRequest> sorted = new ArrayList<>(requests);
        sorted.sort(Comparator.comparing(
            PlanModels.ItemRequest::dayIndex,
            Comparator.nullsLast(Integer::compareTo)
        ));

        Map<Long, PoiEntity> poiMap = poiService.list(plan.getCity(), null, null).stream()
            .collect(Collectors.toMap(PoiEntity::getId, Function.identity()));
        Set<Long> usedAttractions = new HashSet<>();
        List<PlanItemEntity> items = new ArrayList<>();
        int currentDay = 0;
        int order = 0;
        LocalTime previousEnd = null;

        for (PlanModels.ItemRequest request : sorted) {
            if (request.dayIndex() == null || request.dayIndex() < 1 || request.dayIndex() > plan.getDays()) {
                throw new ApiException(400, "item.dayIndex超出行程天数");
            }
            PoiEntity poi = poiMap.get(request.poiId());
            if (poi == null) {
                throw new ApiException(400, "POI不属于当前城市或不存在：" + request.poiId());
            }
            if ("ATTRACTION".equals(poi.getCategory()) && !usedAttractions.add(poi.getId())) {
                throw new ApiException(400, "同一景点不能重复安排：" + poi.getName());
            }
            if (poi.getClosedWeekday() != null
                && poi.getClosedWeekday().equals(plan.getStartDate().plusDays(request.dayIndex() - 1).getDayOfWeek().getValue())) {
                throw new ApiException(400, poi.getName() + "当天闭馆");
            }

            if (request.dayIndex() != currentDay) {
                currentDay = request.dayIndex();
                order = 1;
                previousEnd = null;
            } else {
                order++;
            }

            int transitMin = request.transitMin() == null ? 0 : Math.max(request.transitMin(), 0);
            LocalTime start = previousEnd == null
                ? LocalTime.of(9, 0)
                : previousEnd.plusMinutes(transitMin + 15L);
            LocalTime end = start.plusMinutes(poi.getDurationMin());

            PlanItemEntity item = new PlanItemEntity();
            item.setDayIndex(currentDay);
            item.setSortOrder(order);
            item.setPoiId(poi.getId());
            item.setStartTime(start);
            item.setEndTime(end);
            item.setTransitMin(previousEnd == null ? 0 : transitMin);
            item.setTransitKm(nonNegative(request.transitKm()));
            item.setTransitCost(nonNegative(request.transitCost()));
            item.setItemCost(itemCost(poi, plan.getTravelerCount()));
            item.setNote(request.note());
            items.add(item);
            previousEnd = end;
        }
        return items;
    }

    private static BigDecimal nonNegative(BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
