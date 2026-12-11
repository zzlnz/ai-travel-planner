package com.travelplanner.poi;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.travelplanner.common.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;

@Service
public class PoiService {

    private final PoiMapper poiMapper;

    public PoiService(PoiMapper poiMapper) {
        this.poiMapper = poiMapper;
    }

    public List<PoiEntity> list(String city, String category, String keyword) {
        QueryWrapper<PoiEntity> query = new QueryWrapper<>();
        if (StringUtils.hasText(city)) {
            query.eq("city", city.trim());
        }
        if (StringUtils.hasText(category)) {
            query.eq("category", category.trim().toUpperCase());
        }
        if (StringUtils.hasText(keyword)) {
            query.like("name", keyword.trim());
        }
        query.orderByAsc("city", "category", "id");
        return poiMapper.selectList(query);
    }

    public PoiEntity get(Long id) {
        PoiEntity poi = poiMapper.selectById(id);
        if (poi == null) {
            throw new ApiException(404, "POI不存在");
        }
        return poi;
    }

    public PoiEntity create(PoiEntity input) {
        normalize(input);
        input.setId(null);
        if (input.getStock() == null) {
            input.setStock(100);
        }
        poiMapper.insert(input);
        return input;
    }

    public PoiEntity update(Long id, PoiEntity input) {
        get(id);
        normalize(input);
        input.setId(id);
        poiMapper.updateById(input);
        return get(id);
    }

    public void delete(Long id) {
        get(id);
        try {
            poiMapper.deleteById(id);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(400, "该POI已被行程或订单使用，不能删除");
        }
    }

    private static void normalize(PoiEntity poi) {
        if (!StringUtils.hasText(poi.getCity()) || !StringUtils.hasText(poi.getName())) {
            throw new ApiException(400, "城市和名称不能为空");
        }
        String category = poi.getCategory() == null ? "" : poi.getCategory().trim().toUpperCase();
        if (!category.equals("ATTRACTION") && !category.equals("HOTEL")) {
            throw new ApiException(400, "category只能是ATTRACTION或HOTEL");
        }
        if (poi.getLng() == null || poi.getLat() == null) {
            throw new ApiException(400, "经纬度不能为空");
        }
        if (poi.getPrice() == null || poi.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(400, "价格不能为负数");
        }
        if (poi.getDurationMin() == null || poi.getDurationMin() <= 0) {
            poi.setDurationMin(120);
        }
        if (poi.getIndoor() == null) {
            poi.setIndoor(false);
        }
        if (poi.getStock() == null || poi.getStock() < 0) {
            poi.setStock(100);
        }
        poi.setCity(poi.getCity().trim());
        poi.setName(poi.getName().trim());
        poi.setCategory(category);
        poi.setDistrict(StringUtils.hasText(poi.getDistrict()) ? poi.getDistrict().trim() : "未知区域");
    }
}
