package com.sentiexception.learning.mapper;

import com.sentiexception.framework.auth.LoginPrincipal;
import com.sentiexception.framework.jdbc.GeneratedIds;
import com.sentiexception.learning.domain.dto.CapacityDTO;
import com.sentiexception.learning.domain.dto.PlanDTO;
import com.sentiexception.learning.domain.vo.CapacityVO;
import com.sentiexception.learning.domain.vo.PlanVO;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LearningPlanMapper {
    private final JdbcClient db;

    public List<PlanVO> findPlans(LoginPrincipal actor, LocalDate monday) {
        return db.sql("""
                SELECT id, title, plan_date AS date, estimated_minutes AS estimatedMinutes FROM learning_plan
                WHERE user_id = :user AND plan_date >= :start AND plan_date < :end ORDER BY id
                """).param("user", actor.userId()).param("start", monday).param("end", monday.plusWeeks(1))
                .query(PlanVO.class).list();
    }

    public long insertPlan(String title, PlanDTO input, long userId) {
        return GeneratedIds.insert(db.sql("""
                INSERT INTO learning_plan (user_id, title, plan_date, estimated_minutes)
                VALUES (:user, :title, :date, :minutes)
                """).param("user", userId).param("title", title).param("date", input.date())
                .param("minutes", input.estimatedMinutes()));
    }

    public int saveCapacity(CapacityDTO request, long userId) {
        return db.sql("""
                INSERT INTO learning_capacity (user_id, weekday_minutes, weekend_minutes)
                VALUES (:user, :weekday, :weekend)
                ON DUPLICATE KEY UPDATE weekday_minutes = :weekday, weekend_minutes = :weekend
                """).param("user", userId).param("weekday", request.weekdayMinutes())
                .param("weekend", request.weekendMinutes()).update();
    }

    public Optional<CapacityVO> findCapacity(long user) {
        return db.sql("""
                SELECT weekday_minutes AS weekdayMinutes, weekend_minutes AS weekendMinutes
                FROM learning_capacity WHERE user_id = :user
                """).param("user", user).query(CapacityVO.class).optional();
    }
}
