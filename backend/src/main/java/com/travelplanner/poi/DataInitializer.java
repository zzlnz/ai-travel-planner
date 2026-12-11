package com.travelplanner.poi;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class DataInitializer implements ApplicationRunner {

    private final PoiMapper poiMapper;

    public DataInitializer(PoiMapper poiMapper) {
        this.poiMapper = poiMapper;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (poiMapper.selectCount(null) > 0) {
            return;
        }

        List<PoiEntity> seed = List.of(
            poi("杭州", "西湖景区", "ATTRACTION", "西湖区", 120.148000, 30.259000, 0, 180, false, null, 100),
            poi("杭州", "灵隐寺", "ATTRACTION", "西湖区", 120.101400, 30.240800, 45, 120, false, null, 100),
            poi("杭州", "西溪国家湿地公园", "ATTRACTION", "西湖区", 120.070000, 30.269000, 80, 180, false, null, 100),
            poi("杭州", "宋城", "ATTRACTION", "西湖区", 120.105000, 30.197000, 300, 180, false, null, 100),
            poi("杭州", "浙江省博物馆之江馆", "ATTRACTION", "西湖区", 120.109000, 30.196000, 0, 120, true, 1, 100),
            poi("杭州", "中国茶叶博物馆", "ATTRACTION", "西湖区", 120.119000, 30.229000, 0, 90, true, 1, 100),
            poi("杭州", "雷峰塔", "ATTRACTION", "西湖区", 120.148000, 30.231000, 40, 90, false, null, 100),
            poi("杭州", "河坊街", "ATTRACTION", "上城区", 120.170000, 30.240000, 0, 120, false, null, 100),
            poi("杭州", "杭州西湖国宾馆", "HOTEL", "西湖区", 120.139000, 30.236000, 680, 60, true, null, 20),
            poi("杭州", "杭州君悦酒店", "HOTEL", "上城区", 120.164000, 30.252000, 900, 60, true, null, 20),

            poi("北京", "故宫博物院", "ATTRACTION", "东城区", 116.397000, 39.916000, 60, 240, false, 1, 100),
            poi("北京", "天坛公园", "ATTRACTION", "东城区", 116.410000, 39.882000, 34, 180, false, null, 100),
            poi("北京", "颐和园", "ATTRACTION", "海淀区", 116.275000, 39.999000, 30, 240, false, null, 100),
            poi("北京", "八达岭长城", "ATTRACTION", "延庆区", 116.017000, 40.356000, 40, 240, false, null, 100),
            poi("北京", "中国国家博物馆", "ATTRACTION", "东城区", 116.401000, 39.905000, 0, 180, true, 1, 100),
            poi("北京", "恭王府", "ATTRACTION", "西城区", 116.386000, 39.937000, 40, 120, false, 1, 100),
            poi("北京", "什刹海", "ATTRACTION", "西城区", 116.385000, 39.940000, 0, 120, false, null, 100),
            poi("北京", "国家体育场鸟巢", "ATTRACTION", "朝阳区", 116.391000, 39.993000, 50, 120, false, null, 100),
            poi("北京", "北京饭店", "HOTEL", "东城区", 116.409000, 39.909000, 980, 60, true, null, 20),
            poi("北京", "北京王府井希尔顿酒店", "HOTEL", "东城区", 116.411000, 39.915000, 1100, 60, true, null, 20),

            poi("成都", "成都大熊猫繁育研究基地", "ATTRACTION", "成华区", 104.145000, 30.738000, 55, 240, false, null, 100),
            poi("成都", "杜甫草堂", "ATTRACTION", "青羊区", 104.028000, 30.659000, 50, 120, false, null, 100),
            poi("成都", "武侯祠", "ATTRACTION", "武侯区", 104.047000, 30.645000, 50, 120, false, null, 100),
            poi("成都", "宽窄巷子", "ATTRACTION", "青羊区", 104.053000, 30.669000, 0, 120, false, null, 100),
            poi("成都", "锦里古街", "ATTRACTION", "武侯区", 104.048000, 30.644000, 0, 120, false, null, 100),
            poi("成都", "成都博物馆", "ATTRACTION", "青羊区", 104.064000, 30.657000, 0, 150, true, 1, 100),
            poi("成都", "金沙遗址博物馆", "ATTRACTION", "青羊区", 104.012000, 30.681000, 70, 150, true, 1, 100),
            poi("成都", "人民公园", "ATTRACTION", "青羊区", 104.057000, 30.657000, 0, 120, false, null, 100),
            poi("成都", "成都总府皇冠假日酒店", "HOTEL", "锦江区", 104.081000, 30.656000, 620, 60, true, null, 20),
            poi("成都", "成都博舍酒店", "HOTEL", "锦江区", 104.079000, 30.652000, 1280, 60, true, null, 20)
        );
        seed.forEach(poiMapper::insert);
    }

    private static PoiEntity poi(
        String city,
        String name,
        String category,
        String district,
        double lng,
        double lat,
        double price,
        int durationMin,
        boolean indoor,
        Integer closedWeekday,
        int stock
    ) {
        PoiEntity poi = new PoiEntity();
        poi.setCity(city);
        poi.setName(name);
        poi.setCategory(category);
        poi.setDistrict(district);
        poi.setLng(BigDecimal.valueOf(lng));
        poi.setLat(BigDecimal.valueOf(lat));
        poi.setPrice(BigDecimal.valueOf(price));
        poi.setDurationMin(durationMin);
        poi.setIndoor(indoor);
        poi.setClosedWeekday(closedWeekday);
        poi.setStock(stock);
        return poi;
    }
}
