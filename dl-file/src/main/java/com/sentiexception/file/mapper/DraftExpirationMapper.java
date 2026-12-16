package com.sentiexception.file.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DraftExpirationMapper {
    private final JdbcClient db;

    public int expire(int lifetimeHours) {
        return db.sql("""
                UPDATE file_upload SET status = 2, delete_time = CURRENT_TIMESTAMP
                WHERE status = 0 AND delete_time IS NULL
                AND update_time < TIMESTAMPADD(HOUR, :hours, CURRENT_TIMESTAMP)
                ORDER BY update_time, id LIMIT 500
                """).param("hours", -lifetimeHours).update();
    }
}
