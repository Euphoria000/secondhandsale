package com.campus.mapper;

import com.campus.pojo.GoodsInfo;
import com.campus.pojo.GoodsOrder;
import com.campus.pojo.dto.AdminDashboardTrendDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface GoodsOrderMapper {
    int insert(GoodsOrder goodsOrder);

    // 当前读先锁住商品，再取价和构造快照，避免预读与并发编辑间的竞态。
    @Select("SELECT goods_id,user_id,status,title,description,images,price FROM goods_info WHERE goods_id=#{goodsId} FOR UPDATE")
    GoodsInfo lockGoods(@Param("goodsId") Long goodsId);

    @Select("SELECT CURRENT_TIMESTAMP")
    LocalDateTime now();

    int insertSnapshot(@Param("orderId") Long orderId, @Param("goods") GoodsInfo goods,
                       @Param("inspection") String inspection);

    int updateTrade(@Param("order") GoodsOrder order, @Param("before") String before);

    @Select("SELECT * FROM goods_order WHERE order_id=#{id} FOR UPDATE")
    GoodsOrder lockOrder(@Param("id") Long id);

    GoodsOrder selectById(@Param("orderId") Long orderId);
    List<GoodsOrder> selectByUserId(@Param("userId") Long userId, @Param("type") String type);
    List<GoodsOrder> selectAdminList(@Param("offset") int offset, @Param("limit") int limit,
                                     @Param("keyword") String keyword, @Param("status") Integer status);
    long countAdminList(@Param("keyword") String keyword, @Param("status") Integer status);

    long countPurchaseTotal();
    long countTodayNew();
    long countCompletedTotal();
    long countCompletedToday();
    BigDecimal sumGmvTotal();
    BigDecimal sumGmvToday();
    long countPendingInspections();
    BigDecimal sumRetainedAmount();
    List<AdminDashboardTrendDTO> selectOrderTrend(@Param("startDate") String startDate, @Param("endDate") String endDate);
}
