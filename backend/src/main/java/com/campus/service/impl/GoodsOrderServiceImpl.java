package com.campus.service.impl;

import com.campus.common.PageQuery;
import com.campus.exception.GlobalException;
import com.campus.mapper.GoodsInfoMapper;
import com.campus.mapper.GoodsOrderMapper;
import com.campus.pojo.CreateOrderDTO;
import com.campus.pojo.GoodsInfo;
import com.campus.pojo.GoodsOrder;
import com.campus.pojo.GoodsStatus;
import com.campus.pojo.OrderStatus;
import com.campus.pojo.PageResult;
import com.campus.pojo.TradeType;
import com.campus.service.GoodsOrderService;
import com.campus.service.ProductInspectionService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GoodsOrderServiceImpl implements GoodsOrderService {
    private final GoodsOrderMapper goodsOrderMapper;
    private final GoodsInfoMapper goodsInfoMapper;
    private final ProductInspectionService inspections;
    private final ObjectMapper json;
    private final TradeJournal journal;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GoodsOrder createOrder(CreateOrderDTO dto, Long userId) {
        if (dto == null || dto.getTradeType() == null || dto.getTradeType() != TradeType.BUY.getValue()) {
            throw new GlobalException(400, "仅支持普通购买，请指定 tradeType=0");
        }
        if (dto.getGoodsId() == null || dto.getGoodsId() <= 0) {
            throw new GlobalException(400, "请指定有效的商品编号");
        }
        // 锁定后的当前读同时决定商品归属、成交价和快照，不能先用非锁定查询取价。
        GoodsInfo goods = goodsOrderMapper.lockGoods(dto.getGoodsId());
        if (goods == null || goods.getStatus() != GoodsStatus.ON_SALE.getValue()) {
            throw new GlobalException(409, "商品不存在或已不在售");
        }
        if (goods.getUserId().equals(userId)) throw new GlobalException(400, "不能购买自己发布的商品");
        if (goods.getPrice().compareTo(SettlementService.MIN_AMOUNT) < 0) {
            throw new GlobalException(400, "分阶段交易金额至少为 0.10 元");
        }
        if (goodsInfoMapper.updateStatusCas(goods.getGoodsId(), GoodsStatus.TRADE_LOCKED.getValue(),
                GoodsStatus.ON_SALE.getValue()) != 1) {
            throw new GlobalException(409, "商品状态已变化，请刷新后重试");
        }

        // 仅保存公开摘要，不按是否有报告、审核状态或过期时间决定能否交易。
        Map<String,Object> summary = new java.util.LinkedHashMap<>(inspections.publicSummary(goods.getGoodsId()));
        // 快照固定版本与当时的公开事实，不保存能直接访问当前原件的地址。
        summary.remove("fileUrl");
        String inspection;
        try {
            inspection = json.writeValueAsString(summary);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("商品快照序列化失败",ex);
        }
        LocalDateTime now = goodsOrderMapper.now();
        GoodsOrder order = new GoodsOrder();
        order.setOrderNo("OD" + UUID.randomUUID().toString().replace("-", "").toUpperCase());
        order.setBuyerId(userId);
        order.setSellerId(goods.getUserId());
        order.setGoodsId(goods.getGoodsId());
        order.setGoodsTitle(goods.getTitle());
        order.setGoodsImage(goods.getImages());
        order.setGoodsStatus(GoodsStatus.TRADE_LOCKED.getValue());
        order.setTradeType(TradeType.BUY.getValue());
        order.setCreateTime(now);
        order.setPayDeadline(now.plusMinutes(30));
        order.setAmount(goods.getPrice());
        order.setTradeStage("WAIT_PAYMENT");
        order.setStatus(OrderStatus.IN_PROGRESS.getValue());
        if (goodsOrderMapper.insert(order) != 1 || order.getOrderId() == null
                || goodsOrderMapper.insertSnapshot(order.getOrderId(), goods, inspection) != 1) {
            throw new IllegalStateException("订单或快照未成功保存");
        }
        journal.created(order);
        return order;
    }

    @Override
    public List<GoodsOrder> getMyBuyOrders(Long userId) {
        return goodsOrderMapper.selectByUserId(userId, "buy");
    }

    @Override
    public List<GoodsOrder> getMySellOrders(Long userId) {
        return goodsOrderMapper.selectByUserId(userId, "sell");
    }

    @Override
    public PageResult<GoodsOrder> getAdminOrderList(int pageNum, int pageSize, String keyword, Integer status) {
        int page = PageQuery.normalizePageNum(pageNum);
        int size = PageQuery.normalizePageSize(pageSize);
        int offset = PageQuery.offset(page, size);
        List<GoodsOrder> list = goodsOrderMapper.selectAdminList(offset, size, keyword, status);
        return new PageResult<>(goodsOrderMapper.countAdminList(keyword, status), list);
    }

    @Override
    public GoodsOrder getAdminOrderDetail(Long orderId) {
        GoodsOrder order = goodsOrderMapper.selectById(orderId);
        if (order == null) throw new GlobalException(404, "订单不存在");
        return order;
    }
}
