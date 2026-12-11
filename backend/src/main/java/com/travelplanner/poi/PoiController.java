package com.travelplanner.poi;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pois")
public class PoiController {

    private final PoiService poiService;

    public PoiController(PoiService poiService) {
        this.poiService = poiService;
    }

    @GetMapping
    public List<PoiEntity> list(
        @RequestParam(required = false) String city,
        @RequestParam(required = false) String category,
        @RequestParam(required = false) String keyword
    ) {
        return poiService.list(city, category, keyword);
    }

    @GetMapping("/{id}")
    public PoiEntity get(@PathVariable Long id) {
        return poiService.get(id);
    }

    @PostMapping
    public PoiEntity create(@RequestBody PoiEntity poi) {
        return poiService.create(poi);
    }

    @PutMapping("/{id}")
    public PoiEntity update(@PathVariable Long id, @RequestBody PoiEntity poi) {
        return poiService.update(id, poi);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        poiService.delete(id);
        return Map.of("success", true, "message", "删除成功");
    }
}
