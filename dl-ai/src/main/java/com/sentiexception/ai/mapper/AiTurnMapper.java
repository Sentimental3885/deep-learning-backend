package com.sentiexception.ai.mapper;

import com.sentiexception.ai.domain.query.TurnRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AiTurnMapper {

    List<TurnRow> history(
            @Param("conversationId") long conversationId,
            @Param("beforeId") long beforeId,
            @Param("limit") int limit,
            @Param("now") long now);

    List<TurnRow> context(
            @Param("conversationId") long conversationId,
            @Param("beforeId") long beforeId,
            @Param("limit") int limit);

    Optional<TurnRow> findTurn(@Param("conversationId") long conversationId, @Param("requestId") String requestId);

    void expirePending(@Param("conversationId") long conversationId, @Param("now") long now);

    boolean hasPending(@Param("conversationId") long conversationId);

    void startTurn(
            @Param("conversationId") long conversationId,
            @Param("requestId") String requestId,
            @Param("question") String question,
            @Param("attemptId") String attemptId,
            @Param("deadline") long deadline,
            @Param("now") long now);

    void retryTurn(
            @Param("turnId") long turnId,
            @Param("attemptId") String attemptId,
            @Param("deadline") long deadline,
            @Param("now") long now);

    boolean finishTurn(
            @Param("turnId") long turnId,
            @Param("attemptId") String attemptId,
            @Param("answer") String answer,
            @Param("model") String model,
            @Param("now") long now);
}
