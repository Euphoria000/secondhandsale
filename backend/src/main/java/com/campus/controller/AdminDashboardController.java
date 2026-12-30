package com.campus.controller;

import com.campus.common.Result;
import com.campus.mapper.GoodsInfoMapper;
import com.campus.mapper.GoodsOrderMapper;
import com.campus.mapper.SysUserMapper;
import com.campus.pojo.GoodsQueryDTO;
import com.campus.pojo.dto.AdminDashboardStatsDTO;
import com.campus.pojo.dto.AdminDashboardTrendDTO;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

@Tag(name = "管理端 · 交易概览")
@RestController
@RequestMapping("/api/admin/dashboard")
public class AdminDashboardController {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private GoodsInfoMapper goodsInfoMapper;

    @Autowired
    private GoodsOrderMapper goodsOrderMapper;

    @Operation(summary = "查询交易概览、待审核商品凭证和保留期金额",
            description = "成交额只计已完成的普通购买。pendingInspections 统计待审核商品凭证数量；retainedAmount 只统计已验收且处于保留期的冻结余额（元）。")
    @GetMapping("/stats")
    public Result<AdminDashboardStatsDTO> stats() {
        AdminDashboardStatsDTO dto = new AdminDashboardStatsDTO();
        dto.setUserTotal(sysUserMapper.countAdminList(null, null));
        dto.setUserToday(sysUserMapper.countTodayNew());
        GoodsQueryDTO goodsQueryDTO = new GoodsQueryDTO();
        goodsQueryDTO.setStatus(-1);
        goodsQueryDTO.setPageNum(1);
        goodsQueryDTO.setPageSize(1);
        dto.setGoodsTotal(goodsInfoMapper.countList(goodsQueryDTO));
        dto.setGoodsOnSale(goodsInfoMapper.countOnSale());
        dto.setGoodsToday(goodsInfoMapper.countTodayNew());
        dto.setOrderTotal(goodsOrderMapper.countPurchaseTotal());
        dto.setOrderToday(goodsOrderMapper.countTodayNew());
        dto.setOrderCompletedTotal(goodsOrderMapper.countCompletedTotal());
        dto.setOrderCompletedToday(goodsOrderMapper.countCompletedToday());
        dto.setGmvTotal(goodsOrderMapper.sumGmvTotal());
        dto.setGmvToday(goodsOrderMapper.sumGmvToday());
        dto.setPendingInspections(goodsOrderMapper.countPendingInspections());
        dto.setRetainedAmount(goodsOrderMapper.sumRetainedAmount());
        return Result.success(dto);
    }

    @Operation(summary = "按创建日查询用户、商品和普通购买交易趋势",
            description = "按创建日期汇总，非到账日期。默认 7 天，非正数按 7 天，最多 30 天。")
    @GetMapping("/trend")
    public Result<List<AdminDashboardTrendDTO>> trend(@RequestParam(defaultValue = "7") Integer days) {
        if (days == null || days <= 0) {
            days = 7;
        }
        if (days > 30) {
            days = 30;
        }
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(days - 1L);
        String startDate = start.toString();
        String endDate = end.toString();

        List<AdminDashboardTrendDTO> orders = goodsOrderMapper.selectOrderTrend(startDate, endDate);
        List<AdminDashboardTrendDTO> users = sysUserMapper.selectDailyNewUsers(startDate, endDate);
        List<AdminDashboardTrendDTO> goods = goodsInfoMapper.selectDailyNewGoods(startDate, endDate);

        Map<String, AdminDashboardTrendDTO> map = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            String date = start.plusDays(i).toString();
            AdminDashboardTrendDTO dto = new AdminDashboardTrendDTO();
            dto.setDate(date);
            dto.setOrderCount(0);
            dto.setGmv(java.math.BigDecimal.ZERO);
            dto.setNewUsers(0);
            dto.setNewGoods(0);
            map.put(date, dto);
        }
        if (orders != null) {
            for (AdminDashboardTrendDTO o : orders) {
                AdminDashboardTrendDTO dto = map.get(o.getDate());
                if (dto != null) {
                    dto.setOrderCount(o.getOrderCount());
                    dto.setGmv(o.getGmv() == null ? java.math.BigDecimal.ZERO : o.getGmv());
                }
            }
        }
        if (users != null) {
            for (AdminDashboardTrendDTO u : users) {
                AdminDashboardTrendDTO dto = map.get(u.getDate());
                if (dto != null) {
                    dto.setNewUsers(u.getNewUsers());
                }
            }
        }
        if (goods != null) {
            for (AdminDashboardTrendDTO g : goods) {
                AdminDashboardTrendDTO dto = map.get(g.getDate());
                if (dto != null) {
                    dto.setNewGoods(g.getNewGoods());
                }
            }
        }
        return Result.success(new ArrayList<>(map.values()));
    }
}
