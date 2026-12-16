package com.sentiexception.framework.jdbc;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.util.Objects;

public final class GeneratedIds {
    private GeneratedIds() {
    }

    public static long insert(JdbcClient.StatementSpec statement) {
        var key = new GeneratedKeyHolder();
        statement.update(key, "id");
        return Objects.requireNonNull(key.getKey(), "未返回自增主键").longValue();
    }
}
