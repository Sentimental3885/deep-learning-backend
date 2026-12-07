package com.sentiexception.file;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class DraftExpiration {
    private final JdbcClient db;
    private final int lifetimeHours;

    DraftExpiration(JdbcClient db, @Value("${dl.file.draft-lifetime-hours:72}") int lifetimeHours) {
        if (lifetimeHours < 1) {
            throw new IllegalArgumentException("文件草稿保留期至少为一小时");
        }
        this.db = db;
        this.lifetimeHours = lifetimeHours;
    }

    @Scheduled(cron = "${dl.file.draft-cleanup-cron:0 17 * * * *}", zone = "Asia/Shanghai")
    void expire() {
        db.sql("""
                UPDATE file_upload SET status = 2, delete_time = CURRENT_TIMESTAMP
                WHERE status = 0 AND delete_time IS NULL
                AND update_time < TIMESTAMPADD(HOUR, :hours, CURRENT_TIMESTAMP)
                ORDER BY update_time, id LIMIT 500
                """).param("hours", -lifetimeHours).update();
    }
}
