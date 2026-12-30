package com.campus.service;

import com.campus.pojo.CreateOrderDTO;
import com.campus.pojo.GoodsOrder;
import com.campus.pojo.PageResult;
import java.util.List;

public interface GoodsOrderService {
    GoodsOrder createOrder(CreateOrderDTO dto, Long userId);
    List<GoodsOrder> getMyBuyOrders(Long userId);
    List<GoodsOrder> getMySellOrders(Long userId);
    PageResult<GoodsOrder> getAdminOrderList(int pageNum, int pageSize, String keyword, Integer status);
    GoodsOrder getAdminOrderDetail(Long orderId);
}
