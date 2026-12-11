package com.travelplanner.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.common.ApiException;
import com.travelplanner.poi.PoiEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Service
public class AmapService {

    private static final Map<String, String> CITY_ADCODES = Map.of(
        "杭州", "330100",
        "北京", "110000",
        "成都", "510100"
    );

    private final RestClient restClient;
    private final String apiKey;

    public AmapService(
        RestClient.Builder restClientBuilder,
        @Value("${app.amap.key:}") String apiKey,
        @Value("${app.amap.base-url:https://restapi.amap.com}") String baseUrl
    ) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.apiKey = apiKey;
    }

    public String weather(String city) {
        requireKey();
        String adcode = CITY_ADCODES.get(city);
        if (adcode == null) {
            return "暂无该城市天气数据";
        }

        pauseBetweenCalls();
        try {
            JsonNode root = restClient.get()
                .uri(builder -> builder
                    .path("/v3/weather/weatherInfo")
                    .queryParam("key", apiKey)
                    .queryParam("city", adcode)
                    .queryParam("extensions", "all")
                    .queryParam("output", "JSON")
                    .build())
                .retrieve()
                .body(JsonNode.class);
            if (root == null || !"1".equals(root.path("status").asText())) {
                throw new ApiException(502, "高德天气查询失败");
            }

            JsonNode casts = root.path("forecasts").path(0).path("casts");
            StringBuilder result = new StringBuilder();
            for (int index = 0; index < Math.min(4, casts.size()); index++) {
                JsonNode cast = casts.get(index);
                result.append(cast.path("date").asText())
                    .append(" 白天").append(cast.path("dayweather").asText())
                    .append(" ").append(cast.path("daytemp").asText()).append("℃")
                    .append("，夜间").append(cast.path("nightweather").asText())
                    .append(" ").append(cast.path("nighttemp").asText()).append("℃；");
            }
            return result.toString();
        } catch (RestClientException exception) {
            throw new ApiException(502, "高德天气请求失败：" + exception.getMessage());
        }
    }

    public RouteInfo route(PoiEntity from, PoiEntity to) {
        requireKey();
        pauseBetweenCalls();
        try {
            JsonNode root = restClient.get()
                .uri(builder -> builder
                    .path("/v3/direction/driving")
                    .queryParam("key", apiKey)
                    .queryParam("origin", from.getLng() + "," + from.getLat())
                    .queryParam("destination", to.getLng() + "," + to.getLat())
                    .queryParam("extensions", "base")
                    .queryParam("strategy", 0)
                    .build())
                .retrieve()
                .body(JsonNode.class);
            JsonNode path = root == null ? null : root.path("route").path("paths").path(0);
            if (path == null || path.isMissingNode()) {
                return approximateRoute(from, to);
            }
            double km = path.path("distance").asDouble() / 1000.0;
            int minutes = Math.max(1, (int) Math.ceil(path.path("duration").asDouble() / 60.0));
            return routeInfo(minutes, km);
        } catch (RestClientException exception) {
            return approximateRoute(from, to);
        }
    }

    private static RouteInfo approximateRoute(PoiEntity from, PoiEntity to) {
        double earthRadiusKm = 6371.0;
        double lat1 = Math.toRadians(from.getLat().doubleValue());
        double lat2 = Math.toRadians(to.getLat().doubleValue());
        double deltaLat = lat2 - lat1;
        double deltaLng = Math.toRadians(to.getLng().doubleValue() - from.getLng().doubleValue());
        double value = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
            + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLng / 2) * Math.sin(deltaLng / 2);
        double straightKm = 2 * earthRadiusKm * Math.asin(Math.sqrt(value));
        double roadKm = straightKm * 1.3;
        return routeInfo(Math.max(1, (int) Math.ceil(roadKm / 40.0 * 60.0)), roadKm);
    }

    private static RouteInfo routeInfo(int minutes, double km) {
        BigDecimal distance = BigDecimal.valueOf(km).setScale(2, RoundingMode.HALF_UP);
        BigDecimal cost = BigDecimal.valueOf(Math.max(8.0, km * 0.8)).setScale(2, RoundingMode.HALF_UP);
        return new RouteInfo(minutes, distance, cost);
    }

    private void requireKey() {
        if (!StringUtils.hasText(apiKey)) {
            throw new ApiException(400, "请先在.env填写AMAP_WEB_SERVICE_KEY");
        }
    }

    private static void pauseBetweenCalls() {
        try {
            Thread.sleep(350);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ApiException(500, "高德请求被中断");
        }
    }

    public record RouteInfo(int minutes, BigDecimal km, BigDecimal cost) {
    }
}
