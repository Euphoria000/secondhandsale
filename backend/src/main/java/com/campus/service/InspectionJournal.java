package com.campus.service;

import com.campus.exception.GlobalException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 只记录本系统实际执行的动作。旧版资料不推测审核经过。 */
@Service
@RequiredArgsConstructor
public class InspectionJournal {
    private final JdbcTemplate db;

    public record Event(long eventId, long reportId, int versionNo, String eventType,
                        String actorRole, Long actorId, String actorName, String detail, LocalDateTime createdAt) {}

    @Transactional(propagation=Propagation.MANDATORY)
    public void append(long report, String event, long actor, String role, String detail) {
        db.update("INSERT INTO inspection_event(report_id,event_type,actor_id,actor_role,detail) VALUES(?,?,?,?,?)",
                report,event,actor,role,detail);
    }

    @Transactional(readOnly=true)
    public List<Event> trace(long report, long viewer, boolean admin) {
        var ids=db.queryForList("SELECT goods_id FROM goods_inspection WHERE report_id=? AND (seller_id=? OR ?)",
                Long.class,report,viewer,admin);
        if(ids.isEmpty()) throw new GlobalException(404,"未找到可查看的凭证");
        return db.query("""
                SELECT e.*,i.version_no,u.nickname FROM inspection_event e
                JOIN goods_inspection i ON i.report_id=e.report_id
                JOIN sys_user u ON u.user_id=e.actor_id
                WHERE i.goods_id=? ORDER BY e.event_id
                """, (rs,n)->new Event(rs.getLong("event_id"),rs.getLong("report_id"),rs.getInt("version_no"),
                    rs.getString("event_type"),rs.getString("actor_role"),admin?rs.getLong("actor_id"):null,
                    admin?rs.getString("nickname"):null,rs.getString("detail"),rs.getObject("created_at",LocalDateTime.class)),ids.get(0));
    }
}
