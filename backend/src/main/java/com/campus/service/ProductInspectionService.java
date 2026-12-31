package com.campus.service;

import com.campus.common.PageQuery;
import com.campus.exception.GlobalException;
import com.campus.pojo.GoodsInfo;
import com.campus.pojo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;

/** 凭证域：不发起检测，也不读取或修改订单与资金。所有变更先锁同一商品，再锁凭证。 */
@Service
@RequiredArgsConstructor
public class ProductInspectionService {
    private final JdbcTemplate db;
    private final InspectionFileStore files;
    private final InspectionJournal journal;

    public record Submission(String institution, String reportNo, LocalDateTime inspectedAt,
                             LocalDateTime expiresAt, String changeType, InspectionFileStore.Document document) {}
    private record Version(long id, int number, String state, boolean published, LocalDateTime expires) {}
    private record Item(long seller, String title) {}

    private static final String CURRENT = """
            SELECT i.*,g.title,g.description,CURRENT_TIMESTAMP AS db_now FROM goods_inspection i
            JOIN goods_info g ON g.goods_id=i.goods_id
            """;
    // 优先选明确公示的版本。无公示时仅显示最新流程状态，不恢复任何历史原件。
    private static final String VISIBLE = """
            AND i.report_id=COALESCE((SELECT v.report_id FROM goods_inspection v WHERE v.public_goods=i.goods_id),
                                     (SELECT MAX(v.report_id) FROM goods_inspection v WHERE v.goods_id=i.goods_id))
            """;
    static String displayStatus(String state, LocalDateTime expires, LocalDateTime now) {
        if (!"APPROVED".equals(state)) return state;
        return expires.isAfter(now) ? "VALID" : "EXPIRED";
    }
    private Map<String,Object> view(ResultSet rs, boolean full, boolean admin) throws SQLException {
        var result=new LinkedHashMap<String,Object>();
        var expires=rs.getObject("expires_at", LocalDateTime.class);
        String raw=rs.getString("status");
        String state=displayStatus(raw,expires,rs.getObject("db_now",LocalDateTime.class));
        boolean exposed=rs.getBoolean("published") && "APPROVED".equals(raw);
        if (!full && !exposed && "APPROVED".equals(raw)) return none();
        result.put("status",state);
        result.put("hasInspection",exposed);
        result.put("isExpired","EXPIRED".equals(state));
        if(exposed||full){
            long id=rs.getLong("report_id");
            result.put("reportId",id);
            result.put("versionNo",rs.getInt("version_no"));
            result.put("institution",rs.getString("institution"));
            result.put("reportNo",rs.getString("report_no"));
            result.put("inspectedAt",rs.getObject("inspected_at",LocalDateTime.class));
            result.put("expiresAt",expires);
            result.put("fileUrl","/api/inspections/"+id+"/file");
        }
        if(full){
            result.put("goodsId",rs.getLong("goods_id"));
            result.put("goodsTitle",rs.getString("title"));
            result.put("registeredTitle",rs.getString("item_title"));
            result.put("sellerId",rs.getLong("seller_id"));
            result.put("reviewedAt",rs.getObject("reviewed_at",LocalDateTime.class));
            result.put("createdAt",rs.getObject("created_at",LocalDateTime.class));
            result.put("remark",rs.getString("remark"));
            result.put("revokeReason",rs.getString("revoke_reason"));
            result.put("revokedAt",rs.getObject("revoked_at",LocalDateTime.class));
            result.put("previousReportId",rs.getObject("previous_report_id"));
            result.put("changeType",rs.getString("change_type"));
            result.put("channel",rs.getString("channel"));
            result.put("published",exposed);
            if(admin){
                result.put("goodsDescription",rs.getString("description"));
                result.put("reviewBasis",rs.getString("review_basis"));
                result.put("reviewerId",rs.getObject("reviewer_id"));
                result.put("revokedBy",rs.getObject("revoked_by"));
            }
        }
        return result;
    }
    private static Map<String,Object> none(){
        return Map.of("status","NONE","hasInspection",false,"isExpired",false);
    }
    public Map<String,Object> publicSummary(long goodsId){
        var found=db.query(CURRENT+" WHERE i.goods_id=? "+VISIBLE,(rs,n)->view(rs,false,false),goodsId);
        return found.isEmpty()?none():found.get(0);
    }
    public void attach(List<GoodsInfo> items){
        if(items==null||items.isEmpty()) return;
        var reports=new HashMap<Long,Map<String,Object>>();
        new NamedParameterJdbcTemplate(db).query(CURRENT+" WHERE i.goods_id IN (:ids) "+VISIBLE,
                Map.of("ids",items.stream().map(GoodsInfo::getGoodsId).toList()),
                rs->{ reports.put(rs.getLong("goods_id"),view(rs,false,false)); });
        for(var item:items) item.setInspection(reports.getOrDefault(item.getGoodsId(),none()));
    }
    private Item item(long id,boolean lock){
        var items=db.query("SELECT user_id,title FROM goods_info WHERE goods_id=?"+(lock?" FOR UPDATE":""),
                (rs,n)->new Item(rs.getLong(1),rs.getString(2)),id);
        if(items.isEmpty()) throw new GlobalException(404,"商品不存在");
        return items.get(0);
    }
    private long productOf(long report){
        var result=db.queryForList("SELECT goods_id FROM goods_inspection WHERE report_id=?",Long.class,report);
        if(result.isEmpty()) throw new GlobalException(404,"凭证不存在");
        return result.get(0);
    }
    private LocalDateTime now(){return db.queryForObject("SELECT CURRENT_TIMESTAMP",LocalDateTime.class);}
    private Version version(ResultSet rs,int n) throws SQLException {
        return new Version(rs.getLong("report_id"),rs.getInt("version_no"),rs.getString("status"),
                rs.getBoolean("published"),rs.getObject("expires_at",LocalDateTime.class));
    }
    private Version lockVersion(long id){
        return db.queryForObject("SELECT * FROM goods_inspection WHERE report_id=? FOR UPDATE",this::version,id);
    }
    private Version published(long goods){
        var rows=db.query("SELECT * FROM goods_inspection WHERE public_goods=? FOR UPDATE",this::version,goods);
        return rows.isEmpty()?null:rows.get(0);
    }
    static String changeType(String requested, LocalDateTime prior, LocalDateTime expires){
        if(prior==null){
            if(requested!=null&&!requested.isBlank()&&!"INITIAL".equals(requested)) throw new GlobalException(400,"首次登记不需要指定更新类型");
            return "INITIAL";
        }
        if(requested==null||requested.isBlank()||"UPDATE".equals(requested)) return "UPDATE";
        if(!"RENEWAL".equals(requested)) throw new GlobalException(400,"请选择更新或续期");
        if(!expires.isAfter(prior)) throw new GlobalException(400,"续期的有效截止时间须晚于原凭证");
        return "RENEWAL";
    }
    @Transactional
    public void register(long goods,long seller,Submission data){
        String issuer=data.institution().strip(), number=data.reportNo().strip();
        if(issuer.isBlank()||issuer.length()>100||number.isBlank()||number.length()>64)
            throw new GlobalException(400,"请填写机构（1–100 字）与报告编号（1–64 字）");
        Item item=item(goods,true);
        if(item.seller()!=seller) throw new GlobalException(403,"仅发布者可为本商品登记凭证");
        var inspected=data.inspectedAt().withNano(0);
        var expires=data.expiresAt().withNano(0);
        if(inspected.getYear()<1000||expires.getYear()>9999||inspected.isAfter(now())||!expires.isAfter(inspected))
            throw new GlobalException(400,"请核对质检时间和有效期限");
        var versions=db.query("SELECT * FROM goods_inspection WHERE goods_id=? ORDER BY version_no DESC LIMIT 1 FOR UPDATE",this::version,goods);
        Version latest=versions.isEmpty()?null:versions.get(0);
        if(latest!=null&&"PENDING".equals(latest.state())) throw new GlobalException(409,"已有待审核版本，请先撤回或等待审核");
        var visible=published(goods);
        var reference=visible!=null?visible:latest;
        String type=changeType(data.changeType(),reference==null?null:reference.expires(),expires);
        int seq=latest==null?1:latest.number()+1;
        String key=files.save(data.document());
        db.update("""
            INSERT INTO goods_inspection(goods_id,seller_id,institution,report_no,inspected_at,expires_at,file_key,
                version_no,previous_report_id,channel,change_type,item_title)
            VALUES (?,?,?,?,?,?,?,?,?,'SELLER_UPLOAD',?,?)
            """,goods,seller,issuer,number,inspected,expires,key,seq,latest==null?null:latest.id(),type,item.title());
        long id=db.queryForObject("SELECT report_id FROM goods_inspection WHERE goods_id=? AND version_no=?",Long.class,goods,seq);
        journal.append(id,"REGISTER",seller,"SELLER",switch(type){
            case "INITIAL" -> "首次登记，等待审核";
            case "RENEWAL" -> "提交续期凭证，等待审核";
            default -> "更新凭证，等待审核";
        });
    }
    public List<Map<String,Object>> history(long goods,long seller){
        if(item(goods,false).seller()!=seller) throw new GlobalException(403,"仅发布者可查看该商品的凭证历史");
        return db.query(CURRENT+" WHERE i.goods_id=? ORDER BY i.version_no DESC",(rs,n)->view(rs,true,false),goods);
    }
    @Transactional(readOnly=true)
    public PageResult<Map<String,Object>> list(String status,String keyword,Long goodsId,int page,int size){
        String clause=switch(status==null?"":status){
            case "" -> "1=1";
            case "VALID" -> "i.status='APPROVED' AND i.expires_at>CURRENT_TIMESTAMP";
            case "EXPIRED" -> "i.status='APPROVED' AND i.expires_at<=CURRENT_TIMESTAMP";
            case "PUBLISHED" -> "i.published=1";
            case "ARCHIVED" -> "i.status='APPROVED' AND i.published=0";
            case "PENDING","REJECTED","REVOKED","APPROVED" -> "i.status='"+status+"'";
            default -> throw new GlobalException(400,"未知凭证状态");
        };
        var params=new ArrayList<Object>();
        if(goodsId!=null){clause+=" AND i.goods_id=?";params.add(goodsId);}
        if(keyword!=null&&!keyword.isBlank()){
            clause+=" AND (LOCATE(?,g.title)>0 OR LOCATE(?,i.report_no)>0 OR LOCATE(?,i.institution)>0)";
            params.addAll(Collections.nCopies(3,keyword.strip()));
        }
        int limit=PageQuery.normalizePageSize(size);
        Long count=db.queryForObject("SELECT COUNT(*) FROM goods_inspection i JOIN goods_info g ON i.goods_id=g.goods_id WHERE "+clause,Long.class,params.toArray());
        params.add((PageQuery.normalizePageNum(page)-1L)*limit);params.add(limit);
        var rows=db.query(CURRENT+" WHERE "+clause+" ORDER BY i.report_id DESC LIMIT ?,?",(rs,n)->view(rs,true,true),params.toArray());
        return new PageResult<>(count,rows);
    }
    @Transactional
    public void review(long report,long admin,String decision,String remark,String basis){
        boolean approve="APPROVED".equals(decision);
        if(!approve&&!"REJECTED".equals(decision)) throw new GlobalException(400,"请选择通过或驳回");
        String note=remark==null?"":remark.strip(), evidence=basis==null?"":basis.strip();
        if(note.length()>500||(!approve&&note.isBlank())) throw new GlobalException(400,"驳回须填写原因，审核意见最多 500 字");
        if(evidence.length()>300) throw new GlobalException(400,"审核依据最多 300 字");
        long goods=productOf(report);
        if(item(goods,true).seller()==admin) throw new GlobalException(403,"不得审核本人商品");
        Version target=lockVersion(report);
        if(!"PENDING".equals(target.state())) throw new GlobalException(409,"凭证已处理，请刷新");
        var old=published(goods);
        // 历史过期报告可供参考，但不挤掉当前仍有效的公示版本。
        boolean publish=approve&&mayReplace(old==null?null:old.expires(),target.expires(),now());
        if(publish&&old!=null){
            db.update("UPDATE goods_inspection SET published=0 WHERE report_id=?",old.id());
            journal.append(old.id(),"SUPERSEDE",admin,"ADMIN","由 V"+target.number()+" 替换，原件转入历史档案");
        }
        if(db.update("""
            UPDATE goods_inspection SET status=?,reviewer_id=?,reviewed_at=NOW(),remark=?,review_basis=?,published=?
            WHERE report_id=? AND status='PENDING'
            """,decision,admin,note,evidence,publish,report)!=1) throw new GlobalException(409,"凭证已处理，请刷新");
        journal.append(report,decision,admin,"ADMIN",note.isBlank()?"凭证资料审核通过":note);
        if(approve) journal.append(report,publish?"PUBLISH":"ARCHIVE",admin,"ADMIN",
                publish?"设为当前公示版本":"材料已过期，仅归档，保留原有效公示版本");
    }
    static boolean mayReplace(LocalDateTime prior,LocalDateTime next,LocalDateTime now){
        return prior==null||!prior.isAfter(now)||next.isAfter(now);
    }
    @Transactional
    public void revoke(Long requestedId,long report,long actor,boolean admin,String reason,String expectedState){
        long goods=productOf(report),seller=item(goods,true).seller();
        if(admin ? actor==seller : (actor!=seller||requestedId==null||requestedId!=goods)) throw new GlobalException(403,"无权操作该凭证");
        Version current=lockVersion(report);
        if(expectedState!=null&&!expectedState.equals(current.state())) throw new GlobalException(409,"凭证状态已变化，请刷新后重新确认操作");
        boolean pending="PENDING".equals(current.state());
        if(!pending&&!current.published()&&!(admin&&"APPROVED".equals(current.state()))) throw new GlobalException(409,"当前版本不支持此操作");
        String note=reason==null?"":reason.strip();
        if(note.length()>200) throw new GlobalException(400,"原因最多 200 字");
        String action=admin?"VOID":pending?"WITHDRAW":"UNPUBLISH";
        if(note.isBlank()) note=admin?"管理员作废凭证":pending?"卖家撤回待审材料":"卖家撤下公示";
        close(report,actor,admin?"ADMIN":"SELLER",action,note);
    }
    private void close(long report,long actor,String role,String action,String note){
        if(db.update("""
            UPDATE goods_inspection SET status='REVOKED',published=0,revoked_at=NOW(),revoked_by=?,revoke_reason=?
            WHERE report_id=? AND status IN ('PENDING','APPROVED')
            """,actor,note,report)!=1) throw new GlobalException(409,"凭证状态已变化，请刷新");
        journal.append(report,action,actor,role,note);
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void invalidateOnEdit(long goods,long seller){
        var rows=db.queryForList("""
            SELECT report_id FROM goods_inspection WHERE goods_id=? AND seller_id=? AND (published=1 OR status='PENDING')
            ORDER BY version_no FOR UPDATE
            """,Long.class,goods,seller);
        for(long id:rows) close(id,seller,"SELLER","ITEM_CHANGED","商品资料已修改，需重新登记凭证");
    }
    public InspectionFileStore.Document file(long id,Long user,boolean admin){
        var keys=db.queryForList("""
            SELECT file_key FROM goods_inspection WHERE report_id=? AND (seller_id=? OR ? OR (status='APPROVED' AND published=1))
            """,String.class,id,user,admin);
        if(keys.isEmpty()) throw new GlobalException(404,"凭证不存在或未公开");
        return files.load(keys.get(0));
    }
}
