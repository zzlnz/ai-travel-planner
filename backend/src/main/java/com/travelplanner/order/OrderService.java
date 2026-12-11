package com.travelplanner.order;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.travelplanner.common.ApiException;
import com.travelplanner.poi.PoiEntity;
import com.travelplanner.poi.PoiMapper;
import com.travelplanner.poi.PoiService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderMapper orderMapper;
    private final PoiMapper poiMapper;
    private final PoiService poiService;

    public OrderService(OrderMapper orderMapper, PoiMapper poiMapper, PoiService poiService) {
        this.orderMapper = orderMapper;
        this.poiMapper = poiMapper;
        this.poiService = poiService;
    }

    @Transactional
    public OrderEntity create(Long userId, OrderRequest request) {
        if (request == null || request.poiId() == null || request.visitDate() == null) {
            throw new ApiException(400, "poiId和visitDate不能为空");
        }
        if (request.qty() == null || request.qty() <= 0) {
            throw new ApiException(400, "数量必须大于0");
        }

        PoiEntity poi = poiService.get(request.poiId());
        if (poi.getStock() < request.qty()) {
            throw new ApiException(400, "库存不足");
        }
        poi.setStock(poi.getStock() - request.qty());
        poiMapper.updateById(poi);

        OrderEntity order = new OrderEntity();
        order.setOrderNo(UUID.randomUUID().toString().replace("-", ""));
        order.setUserId(userId);
        order.setPoiId(poi.getId());
        order.setQty(request.qty());
        order.setVisitDate(request.visitDate());
        order.setUnitPrice(poi.getPrice());
        order.setTotalAmount(poi.getPrice().multiply(BigDecimal.valueOf(request.qty())));
        order.setStatus("PENDING");
        orderMapper.insert(order);
        return order;
    }

    public List<OrderEntity> list(Long userId) {
        return orderMapper.selectList(new QueryWrapper<OrderEntity>()
            .eq("user_id", userId)
            .orderByDesc("id"));
    }

    @Transactional
    public OrderEntity pay(Long userId, Long orderId) {
        OrderEntity order = requireOwned(userId, orderId);
        if (!"PENDING".equals(order.getStatus())) {
            throw new ApiException(400, "只有待支付订单可以支付");
        }
        order.setStatus("PAID");
        orderMapper.updateById(order);
        return order;
    }

    @Transactional
    public OrderEntity cancel(Long userId, Long orderId) {
        OrderEntity order = requireOwned(userId, orderId);
        if ("CANCELLED".equals(order.getStatus())) {
            throw new ApiException(400, "订单已经取消");
        }
        PoiEntity poi = poiService.get(order.getPoiId());
        poi.setStock(poi.getStock() + order.getQty());
        poiMapper.updateById(poi);
        order.setStatus("CANCELLED");
        orderMapper.updateById(order);
        return order;
    }

    private OrderEntity requireOwned(Long userId, Long orderId) {
        OrderEntity order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new ApiException(404, "订单不存在");
        }
        return order;
    }

    public record OrderRequest(Long poiId, Integer qty, LocalDate visitDate) {
    }
}
