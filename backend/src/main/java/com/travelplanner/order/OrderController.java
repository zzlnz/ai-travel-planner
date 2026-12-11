package com.travelplanner.order;

import com.travelplanner.common.AuthContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public OrderEntity create(@RequestBody OrderService.OrderRequest request) {
        return orderService.create(AuthContext.getUserId(), request);
    }

    @GetMapping
    public List<OrderEntity> list() {
        return orderService.list(AuthContext.getUserId());
    }

    @PostMapping("/{id}/pay")
    public OrderEntity pay(@PathVariable Long id) {
        return orderService.pay(AuthContext.getUserId(), id);
    }

    @PostMapping("/{id}/cancel")
    public OrderEntity cancel(@PathVariable Long id) {
        return orderService.cancel(AuthContext.getUserId(), id);
    }
}
