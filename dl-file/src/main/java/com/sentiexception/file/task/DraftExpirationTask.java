package com.sentiexception.file.task;

import com.sentiexception.file.mapper.DraftExpirationMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DraftExpirationTask {
    private final DraftExpirationMapper mapper;
    private final int lifetimeHours;

    DraftExpirationTask(DraftExpirationMapper mapper, @Value("${dl.file.draft-lifetime-hours:72}") int lifetimeHours) {
        if (lifetimeHours < 1) {
            throw new IllegalArgumentException("文件草稿保留期至少为一小时");
        }
        this.mapper = mapper;
        this.lifetimeHours = lifetimeHours;
    }

    @Scheduled(cron = "${dl.file.draft-cleanup-cron:0 17 * * * *}", zone = "Asia/Shanghai")
    public void expire() {
        mapper.expire(lifetimeHours);
    }
}
