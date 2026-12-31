package com.campus.service.impl;

import com.campus.exception.GlobalException;
import com.campus.mapper.GoodsInfoMapper;
import com.campus.pojo.GoodsInfo;
import com.campus.service.ProductInspectionService;
import com.campus.pojo.GoodsQueryDTO;
import com.campus.pojo.GoodsStatus;
import com.campus.pojo.PageResult;
import com.campus.service.GoodsInfoService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class GoodsInfoServiceImpl implements GoodsInfoService {

    @Autowired
    private GoodsInfoMapper goodsInfoMapper;
    @Autowired
    private ProductInspectionService inspections;

    // 浏览量防刷：同一 IP 对同一商品 5 分钟内只计一次浏览
    private final Cache<String, Boolean> viewCache = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .maximumSize(10000)
            .build();

    @Override
    public void publish(GoodsInfo goodsInfo, Long userId) {
        goodsInfo.setUserId(userId);
        goodsInfo.setStatus(0); // 0-在售
        goodsInfo.setViewCount(0);
        goodsInfo.setCreateTime(LocalDateTime.now());
        
        goodsInfoMapper.insert(goodsInfo);
    }

    @Override
    public PageResult<GoodsInfo> getList(GoodsQueryDTO query) {
        int pageNum = query.getSafePageNum();
        int pageSize = query.getSafePageSize();
        int offset = (pageNum - 1) * pageSize;
        List<GoodsInfo> list = goodsInfoMapper.selectList(query, offset, pageSize);
        long total = goodsInfoMapper.countList(query);
        inspections.attach(list);
        return new PageResult<>(total, list);
    }

    @Override
    public GoodsInfo getDetail(Long goodsId, String clientIp) {
        GoodsInfo goodsInfo = goodsInfoMapper.selectById(goodsId);
        if (goodsInfo != null) {
            goodsInfo.setInspection(inspections.publicSummary(goodsId));
            String cacheKey = clientIp + ":" + goodsId;
            if (viewCache.getIfPresent(cacheKey) == null) {
                goodsInfoMapper.updateViewCount(goodsId);
                viewCache.put(cacheKey, true);
            }
        }
        return goodsInfo;
    }

    @Override
    public void updateStatus(Long goodsId, Integer status, Long userId) {
        GoodsInfo goods = goodsInfoMapper.selectById(goodsId);
        if (goods == null || !goods.getUserId().equals(userId)) {
            throw new GlobalException("商品不存在或无权操作");
        }
        if (!Objects.equals(status, GoodsStatus.ON_SALE.getValue()) && !Objects.equals(status, GoodsStatus.OFF_SHELF.getValue())) {
            throw new GlobalException("状态值错误");
        }
        if (Objects.equals(goods.getStatus(), GoodsStatus.SOLD.getValue())) {
            throw new GlobalException("已售出商品不可修改状态");
        }
        if (!Objects.equals(goods.getStatus(), GoodsStatus.ON_SALE.getValue())
                && !Objects.equals(goods.getStatus(), GoodsStatus.OFF_SHELF.getValue())) {
            throw new GlobalException(409, "交易锁定中的商品不可上下架");
        }
        int rows = goodsInfoMapper.updateStatusCas(goodsId, status, goods.getStatus());
        if (rows == 0) {
            throw new GlobalException("商品状态已变更，请刷新后重试");
        }
    }

    @Override
    public void updateStatusByAdmin(Long goodsId, Integer status) {
        if (goodsId == null || status == null) {
            throw new GlobalException("参数错误");
        }
        if (!Objects.equals(status, 0) && !Objects.equals(status, 2)) {
            throw new GlobalException("状态值错误");
        }
        GoodsInfo goods = goodsInfoMapper.selectById(goodsId);
        if (goods == null) {
            throw new GlobalException("商品不存在");
        }
        if (Objects.equals(goods.getStatus(), 1)) {
            throw new GlobalException("已售出商品不可修改状态");
        }
        if (!Objects.equals(goods.getStatus(), GoodsStatus.ON_SALE.getValue())
                && !Objects.equals(goods.getStatus(), GoodsStatus.OFF_SHELF.getValue())) {
            throw new GlobalException(409, "交易锁定中的商品不可上下架");
        }
        int rows = goodsInfoMapper.updateStatusCas(goodsId, status, goods.getStatus());
        if (rows == 0) {
            throw new GlobalException("商品状态已变更，请刷新后重试");
        }
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void updateGoods(GoodsInfo goodsInfo, Long userId) {
        GoodsInfo goods = goodsInfoMapper.lockForInspection(goodsInfo.getGoodsId());
        if (goods == null || !goods.getUserId().equals(userId)) {
            throw new GlobalException("商品不存在或无权操作");
        }
        if (goodsInfoMapper.updateGoods(goodsInfo) != 1) {
            throw new GlobalException(409, "交易中，商品资料已锁定");
        }
        if (!Objects.equals(goods.getTitle(),goodsInfo.getTitle()) || !Objects.equals(goods.getCategoryId(),goodsInfo.getCategoryId())
                || (goodsInfo.getDescription()!=null && !Objects.equals(goods.getDescription(),goodsInfo.getDescription()))) {
            inspections.invalidateOnEdit(goods.getGoodsId(),userId);
        }
    }
}
