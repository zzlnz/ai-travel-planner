package com.travelplanner.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelplanner.common.ApiException;
import com.travelplanner.plan.PlanEntity;
import com.travelplanner.plan.PlanItemEntity;
import com.travelplanner.plan.PlanModels;
import com.travelplanner.plan.PlanService;
import com.travelplanner.poi.PoiEntity;
import com.travelplanner.poi.PoiService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AiPlanService {

    private final PoiService poiService;
    private final AmapService amapService;
    private final DeepSeekClient deepSeekClient;
    private final PlanService planService;
    private final ObjectMapper objectMapper;

    public AiPlanService(
        PoiService poiService,
        AmapService amapService,
        DeepSeekClient deepSeekClient,
        PlanService planService,
        ObjectMapper objectMapper
    ) {
        this.poiService = poiService;
        this.amapService = amapService;
        this.deepSeekClient = deepSeekClient;
        this.planService = planService;
        this.objectMapper = objectMapper;
    }

    public PlanModels.PlanView generate(Long userId, PlanModels.AiGenerateRequest request) {
        validateGenerateRequest(request);
        List<PoiEntity> pois = poiService.list(request.city(), null, null);
        if (pois.isEmpty()) {
            throw new ApiException(400, "该城市暂无POI数据");
        }

        String weather = amapService.weather(request.city());
        String prompt = buildGeneratePrompt(request, pois, weather);
        JsonNode root = parseJson(deepSeekClient.chat(prompt));

        PlanEntity plan = new PlanEntity();
        plan.setUserId(userId);
        plan.setTitle(root.path("title").asText(request.city() + request.days() + "日游"));
        plan.setCity(request.city().trim());
        plan.setStartDate(request.startDate());
        plan.setDays(request.days());
        plan.setTravelerCount(request.travelerCount());
        plan.setBudget(request.budget());
        plan.setPreference(request.preference());

        Map<Long, PoiEntity> poiMap = poiMap(pois);
        Set<Long> usedAttractions = new HashSet<>();
        List<PlanItemEntity> items = new ArrayList<>();
        JsonNode days = root.path("days");
        if (!days.isArray() || days.size() != request.days()) {
            throw new ApiException(500, "AI返回的天数不正确");
        }
        for (int index = 0; index < days.size(); index++) {
            int dayIndex = index + 1;
            items.addAll(buildDayItems(plan, dayIndex, parseStops(days.get(index), poiMap), poiMap, usedAttractions));
        }
        return planService.saveGenerated(plan, items);
    }

    public PlanModels.PlanView modifyDay(Long userId, Long planId, PlanModels.ModifyDayRequest request) {
        if (request == null || request.dayIndex() == null || !StringUtils.hasText(request.message())) {
            throw new ApiException(400, "dayIndex和修改要求不能为空");
        }
        PlanModels.PlanView current = planService.get(userId, planId);
        PlanEntity plan = current.plan();
        if (request.dayIndex() < 1 || request.dayIndex() > plan.getDays()) {
            throw new ApiException(400, "dayIndex超出行程天数");
        }

        List<PoiEntity> pois = poiService.list(plan.getCity(), null, null);
        Map<Long, PoiEntity> poiMap = poiMap(pois);
        Set<Long> usedAttractions = new HashSet<>();
        for (PlanModels.ItemView item : current.items()) {
            if (item.item().getDayIndex() != request.dayIndex()
                && "ATTRACTION".equals(item.poi().getCategory())) {
                usedAttractions.add(item.poi().getId());
            }
        }

        String weather = amapService.weather(plan.getCity());
        String prompt = buildModifyPrompt(plan, current, request, pois, weather, usedAttractions);
        JsonNode root = parseJson(deepSeekClient.chat(prompt));
        List<PlanItemEntity> items = buildDayItems(
            plan,
            request.dayIndex(),
            parseStops(root, poiMap),
            poiMap,
            usedAttractions
        );
        return planService.replaceDay(userId, planId, request.dayIndex(), items);
    }

    private List<PlanItemEntity> buildDayItems(
        PlanEntity plan,
        int dayIndex,
        List<Stop> stops,
        Map<Long, PoiEntity> poiMap,
        Set<Long> usedAttractions
    ) {
        int weekday = plan.getStartDate().plusDays(dayIndex - 1L).getDayOfWeek().getValue();
        // AI可能返回无效、重复或闭馆的景点，这里剔除而不是让整次请求失败
        List<Stop> valid = new ArrayList<>();
        Set<Long> daySeen = new HashSet<>();
        for (Stop stop : stops) {
            PoiEntity poi = poiMap.get(stop.poiId());
            if (poi == null || !daySeen.add(poi.getId())) {
                continue;
            }
            if ("ATTRACTION".equals(poi.getCategory())) {
                if (usedAttractions.contains(poi.getId())) {
                    continue;
                }
                if (poi.getClosedWeekday() != null && poi.getClosedWeekday() == weekday) {
                    continue;
                }
            }
            valid.add(stop);
        }
        if (valid.isEmpty()) {
            throw new ApiException(500, "AI返回的安排无效，请重试");
        }
        if (valid.size() > 6) {
            valid = valid.subList(0, 6);
        }
        boolean hasAttraction = valid.stream()
            .anyMatch(stop -> "ATTRACTION".equals(poiMap.get(stop.poiId()).getCategory()));
        if (!hasAttraction) {
            throw new ApiException(500, "AI返回的安排缺少景点，请重试");
        }

        List<PlanItemEntity> items = new ArrayList<>();
        PoiEntity previous = null;
        LocalTime previousEnd = null;
        for (int index = 0; index < valid.size(); index++) {
            Stop stop = valid.get(index);
            PoiEntity poi = poiMap.get(stop.poiId());
            if ("ATTRACTION".equals(poi.getCategory())) {
                usedAttractions.add(poi.getId());
            }

            AmapService.RouteInfo route = previous == null ? null : amapService.route(previous, poi);
            int transitMin = route == null ? 0 : route.minutes();
            LocalTime start = previousEnd == null
                ? LocalTime.of(9, 0)
                : previousEnd.plusMinutes(transitMin + 15L);
            LocalTime end = start.plusMinutes(poi.getDurationMin());

            PlanItemEntity item = new PlanItemEntity();
            item.setDayIndex(dayIndex);
            item.setSortOrder(index + 1);
            item.setPoiId(poi.getId());
            item.setStartTime(start);
            item.setEndTime(end);
            item.setTransitMin(transitMin);
            item.setTransitKm(route == null ? BigDecimal.ZERO : route.km());
            item.setTransitCost(route == null ? BigDecimal.ZERO : route.cost());
            item.setItemCost(PlanService.itemCost(poi, plan.getTravelerCount()));
            item.setNote(stop.note());
            items.add(item);

            previous = poi;
            previousEnd = end;
        }
        return items;
    }

    private List<Stop> parseStops(JsonNode node, Map<Long, PoiEntity> poiMap) {
        JsonNode stopsNode = node.path("stops");
        if (!stopsNode.isArray()) {
            throw new ApiException(500, "AI返回缺少stops数组");
        }
        List<Stop> stops = new ArrayList<>();
        for (JsonNode stopNode : stopsNode) {
            long poiId = stopNode.path("poiId").asLong(-1);
            if (!poiMap.containsKey(poiId)) {
                // 跳过无效ID，由buildDayItems统一过滤
                continue;
            }
            stops.add(new Stop(poiId, stopNode.path("note").asText("")));
        }
        return stops;
    }

    private JsonNode parseJson(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException exception) {
            throw new ApiException(500, "AI返回的JSON无法解析");
        }
    }

    private static Map<Long, PoiEntity> poiMap(List<PoiEntity> pois) {
        Map<Long, PoiEntity> map = new HashMap<>();
        for (PoiEntity poi : pois) {
            map.put(poi.getId(), poi);
        }
        return map;
    }

    private static void validateGenerateRequest(PlanModels.AiGenerateRequest request) {
        if (request == null || !StringUtils.hasText(request.city()) || request.startDate() == null) {
            throw new ApiException(400, "城市和开始日期不能为空");
        }
        if (request.days() == null || request.days() < 1 || request.days() > 5) {
            throw new ApiException(400, "AI规划天数需为1到5天");
        }
        if (request.travelerCount() == null || request.travelerCount() < 1 || request.travelerCount() > 20) {
            throw new ApiException(400, "出行人数需为1到20人");
        }
        if (request.budget() == null || request.budget().compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(400, "预算不能为负数");
        }
    }

    private static String buildGeneratePrompt(
        PlanModels.AiGenerateRequest request,
        List<PoiEntity> pois,
        String weather
    ) {
        return """
            你是旅游行程规划助手。请根据本地POI和天气生成JSON行程。
            城市：%s；开始日期：%s；天数：%s；人数：%s；预算：%s；偏好：%s。
            每天对应的日期与星期：%s
            天气：%s
            可选POI：%s
            规则：每天安排2到5个POI，其中至少1个景点；每天最后一个POI选择酒店；景点不能跨天重复；闭馆日不要安排；尽量顺路并控制预算。
            只输出JSON，不要解释。格式：
            {"title":"行程标题","days":[{"dayIndex":1,"stops":[{"poiId":1,"note":"安排理由"}]}]}
            """.formatted(
            request.city(), request.startDate(), request.days(), request.travelerCount(),
            request.budget(), StringUtils.hasText(request.preference()) ? request.preference() : "无",
            describeDays(request.startDate(), request.days()),
            weather, describePois(pois)
        );
    }

    private static String buildModifyPrompt(
        PlanEntity plan,
        PlanModels.PlanView current,
        PlanModels.ModifyDayRequest request,
        List<PoiEntity> pois,
        String weather,
        Set<Long> usedAttractions
    ) {
        StringBuilder currentDay = new StringBuilder();
        current.items().stream()
            .filter(item -> item.item().getDayIndex() == request.dayIndex())
            .forEach(item -> currentDay.append(item.poi().getId()).append(":")
                .append(item.poi().getName()).append("；"));
        return """
            你是旅游行程局部修改助手。只重排指定的一天，其他天不能变化。
            城市：%s；日期：%s；人数：%s；预算：%s；天气：%s。
            要修改第%s天，用户要求：%s。
            当前安排：%s
            可选POI：%s
            规则：只输出这一天的JSON；安排2到5个POI，其中至少1个景点；最后一个POI选择酒店；闭馆日不要安排。
            重要：标注了「已占用」的景点已被其他天使用，绝对不能选择；一天之内也不能重复同一个景点。
            只输出JSON，不要解释。格式：
            {"dayIndex":%s,"stops":[{"poiId":1,"note":"修改理由"}]}
            """.formatted(
            plan.getCity(), dayInfo(plan.getStartDate(), request.dayIndex()), plan.getTravelerCount(),
            plan.getBudget(), weather, request.dayIndex(), request.message(), currentDay,
            describePois(pois, usedAttractions), request.dayIndex()
        );
    }

    private static String describeDays(java.time.LocalDate startDate, Integer days) {
        StringBuilder builder = new StringBuilder();
        for (int dayIndex = 1; dayIndex <= days; dayIndex++) {
            builder.append(dayInfo(startDate, dayIndex)).append("；");
        }
        return builder.toString();
    }

    private static String dayInfo(java.time.LocalDate startDate, int dayIndex) {
        java.time.LocalDate date = startDate.plusDays(dayIndex - 1L);
        return "第" + dayIndex + "天=" + date + "(" + WEEKDAY_NAMES[date.getDayOfWeek().getValue()] + ")";
    }

    private static String describePois(List<PoiEntity> pois) {
        return describePois(pois, Set.of());
    }

    private static String describePois(List<PoiEntity> pois, Set<Long> usedAttractions) {
        StringBuilder builder = new StringBuilder();
        for (PoiEntity poi : pois) {
            builder.append(poi.getId()).append("=").append(poi.getName())
                .append("[").append(poi.getCategory()).append(",").append(poi.getDistrict())
                .append(",价格").append(poi.getPrice())
                .append(",时长").append(poi.getDurationMin())
                .append(",室内").append(Boolean.TRUE.equals(poi.getIndoor()))
                .append(",闭馆").append(poi.getClosedWeekday() == null
                    ? "无" : WEEKDAY_NAMES[poi.getClosedWeekday()])
                .append("]");
            if (usedAttractions.contains(poi.getId())) {
                builder.append("(已占用,禁止选择)");
            }
            builder.append("；");
        }
        return builder.toString();
    }

    private static final String[] WEEKDAY_NAMES = {"", "周一", "周二", "周三", "周四", "周五", "周六", "周日"};

    private record Stop(Long poiId, String note) {
    }
}
