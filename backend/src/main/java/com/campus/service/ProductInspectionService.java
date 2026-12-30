package com.campus.service;

import com.campus.common.PageQuery;
import com.campus.exception.GlobalException;
import com.campus.pojo.GoodsInfo;
import com.campus.pojo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;

/** 商品凭证域：只维护资料和审核版本，不调用订单或资金服务。 */
@Service
@RequiredArgsConstructor
public class ProductInspectionService {
    private final JdbcTemplate db;
    private final InspectionFileStore files;
    private static final String CURRENT = """
            SELECT i.*,g.title, CURRENT_TIMESTAMP AS db_now FROM goods_inspection i
            JOIN goods_info g ON g.goods_id=i.goods_id
            """;
    private static final String LATEST = """
             AND i.report_id=(SELECT MAX(v.report_id) FROM goods_inspection v WHERE v.goods_id=i.goods_id)
            """;
    static String displayStatus(String state, LocalDateTime expires, LocalDateTime now) {
        if (!"APPROVED".equals(state)) return state;
        return expires.isAfter(now) ? "VALID" : "EXPIRED";
    }
    private Map<String,Object> view(ResultSet rs,boolean full) throws SQLException {
        var result=new LinkedHashMap<String,Object>();
        var expires=rs.getObject("expires_at", LocalDateTime.class);
        String state=displayStatus(rs.getString("status"),expires,rs.getObject("db_now",LocalDateTime.class));
        boolean exposed="VALID".equals(state)||"EXPIRED".equals(state);
        result.put("status",state);
        result.put("hasInspection",exposed);
        result.put("isExpired","EXPIRED".equals(state));
        if (exposed||full) {
            long id=rs.getLong("report_id");
            result.put("reportId",id);
            result.put("institution",rs.getString("institution"));
            result.put("reportNo",rs.getString("report_no"));
            result.put("inspectedAt",rs.getObject("inspected_at",LocalDateTime.class));
            result.put("expiresAt",expires);
            result.put("fileUrl","/api/inspections/"+id+"/file");
        }
        if (full) {
            result.put("goodsId",rs.getLong("goods_id"));
            result.put("goodsTitle",rs.getString("title"));
            result.put("sellerId",rs.getLong("seller_id"));
            result.put("reviewedAt",rs.getObject("reviewed_at",LocalDateTime.class));
            result.put("createdAt",rs.getObject("created_at",LocalDateTime.class));
            result.put("remark","REVOKED".equals(state) ? rs.getString("revoke_reason") : rs.getString("remark"));
        }
        return result;
    }
    private static Map<String,Object> none() {
        return Map.of("status","NONE","hasInspection",false,"isExpired",false);
    }
    public Map<String,Object> publicSummary(long goodsId) {
        var found=db.query(CURRENT+" WHERE i.goods_id=? ORDER BY i.report_id DESC LIMIT 1",(rs,n)->view(rs,false),goodsId);
        return found.isEmpty()?none():found.get(0);
    }
    public void attach(List<GoodsInfo> items) {
        if (items==null || items.isEmpty()) return;
        var reports=new HashMap<Long,Map<String,Object>>();
        new NamedParameterJdbcTemplate(db).query(CURRENT+" WHERE i.goods_id IN (:ids) "+LATEST,
                Map.of("ids",items.stream().map(GoodsInfo::getGoodsId).toList()),
                rs->{ reports.put(rs.getLong("goods_id"),view(rs,false)); });
        for (var item:items) item.setInspection(reports.getOrDefault(item.getGoodsId(),none()));
    }
    private long owner(long goodsId,boolean lock) {
        var users=db.queryForList("SELECT user_id FROM goods_info WHERE goods_id=?"+(lock?" FOR UPDATE":""),Long.class,goodsId);
        if(users.isEmpty()) throw new GlobalException(404,"商品不存在");
        return users.get(0);
    }
    private void ensureOwner(long goodsId,long user,boolean lock) {
        if (owner(goodsId,lock)!=user) throw new GlobalException(403,"仅发布者可管理该商品的凭证");
    }
    private LocalDateTime now(){return db.queryForObject("SELECT CURRENT_TIMESTAMP",LocalDateTime.class);}
    @Transactional
    public void submit(long id, long user, String institution, String reportNo, LocalDateTime inspected,
                       LocalDateTime expires, MultipartFile file) {
        String issuer=institution.strip(), number=reportNo.strip();
        if(issuer.isBlank()||issuer.length()>100||number.isBlank()||number.length()>64)
            throw new GlobalException(400,"请填写机构（1–100 字）与报告编号（1–64 字）");
        if(inspected.isAfter(now())||!expires.isAfter(inspected)) throw new GlobalException(400,"请核对质检时间和有效期限");
        ensureOwner(id,user,true);
        var state=db.queryForList("SELECT status FROM goods_inspection WHERE goods_id=? ORDER BY report_id DESC LIMIT 1 FOR UPDATE",String.class,id);
        if(state.contains("PENDING")) throw new GlobalException(409,"请等待原凭证审核或先撤销");
        var document=InspectionFileStore.validate(file);
        String key=files.save(document);
        db.update("""
                INSERT INTO goods_inspection(goods_id,seller_id,institution,report_no,inspected_at,expires_at,file_key)
                VALUES (?,?,?,?,?,?,?)
                """,id,user,issuer,number,inspected,expires,key);
    }
    public List<Map<String,Object>> history(long goodsId,long user) {
        ensureOwner(goodsId,user,false);
        return db.query(CURRENT+" WHERE i.goods_id=? ORDER BY i.report_id DESC",(rs,n)->view(rs,true),goodsId);
    }
    public PageResult<Map<String,Object>> list(String status,int page,int size) {
        String clause=switch(status==null?"":status){
            case "" -> "1=1";
            case "VALID" -> "i.status='APPROVED' AND i.expires_at>CURRENT_TIMESTAMP";
            case "EXPIRED" -> "i.status='APPROVED' AND i.expires_at<=CURRENT_TIMESTAMP";
            case "PENDING","REJECTED","REVOKED","APPROVED" -> "i.status='"+status+"'";
            default -> throw new GlobalException(400,"未知凭证状态");
        };
        int limit=PageQuery.normalizePageSize(size);
        long offset=(PageQuery.normalizePageNum(page)-1L)*limit;
        Long count=db.queryForObject("SELECT COUNT(*) FROM goods_inspection i WHERE "+clause,Long.class);
        return new PageResult<>(count,db.query(CURRENT+" WHERE "+clause+" ORDER BY i.report_id DESC LIMIT ?,?",(rs,n)->view(rs,true),offset,limit));
    }
    private long productOf(long reportId){
        var list=db.queryForList("SELECT goods_id FROM goods_inspection WHERE report_id=?",Long.class,reportId);
        if(list.isEmpty()) throw new GlobalException(404,"凭证不存在");
        return list.get(0);
    }
    @Transactional
    public void review(long reportId,long admin,String decision,String remark){
        if(!"APPROVED".equals(decision)&&!"REJECTED".equals(decision)) throw new GlobalException(400,"请选择通过或驳回");
        String note=remark==null?"":remark.strip();
        if(note.length()>500||("REJECTED".equals(decision)&&note.isEmpty())) throw new GlobalException(400,"驳回须填写原因，审核意见最多 500 字");
        long id=productOf(reportId);
        if(owner(id,true)==admin) throw new GlobalException(403,"不得审核本人商品");
        if(db.update("""
            UPDATE goods_inspection SET status=?,reviewer_id=?,reviewed_at=NOW(),remark=?
            WHERE report_id=? AND goods_id=? AND status='PENDING'
            """,decision,admin,note,reportId,id)!=1) throw new GlobalException(409,"凭证已处理，请刷新");
    }
    @Transactional
    public void revoke(Long requestedId,long reportId,long actor,boolean admin){
        long id=productOf(reportId),seller=owner(id,true);
        if(admin ? actor==seller : (actor!=seller || requestedId==null || requestedId!=id)) throw new GlobalException(403,"无权作废该凭证");
        if(db.update("""
                UPDATE goods_inspection SET status='REVOKED',revoked_at=NOW(),revoked_by=?,revoke_reason=?
                WHERE report_id=? AND status IN ('PENDING','APPROVED')
                """,actor,admin?"管理员作废":"卖家撤销",reportId)!=1) throw new GlobalException(409,"凭证已失效或状态不支持撤销");
    }
    // 修改商品资料时先由调用方锁住商品；系统不再展示可能对应旧描述的凭证。
    public void invalidateOnEdit(long goodsId,long seller){
        db.update("""
                UPDATE goods_inspection SET status='REVOKED',revoked_at=NOW(),revoked_by=?,revoke_reason='商品资料已修改，请重新提交'
                WHERE goods_id=? AND seller_id=? AND status IN ('PENDING','APPROVED')
                ORDER BY report_id DESC LIMIT 1
                """,seller,goodsId,seller);
    }
    public InspectionFileStore.Document file(long id,Long user,boolean admin){
        String sql="SELECT i.file_key FROM goods_inspection i WHERE i.report_id=? AND (i.seller_id=? OR ? OR (i.status='APPROVED' "+LATEST+"))";
        var keys=db.queryForList(sql,String.class,id,user,admin);
        if(keys.isEmpty()) throw new GlobalException(404,"凭证不存在或未公开");
        return files.load(keys.get(0));
    }
}
