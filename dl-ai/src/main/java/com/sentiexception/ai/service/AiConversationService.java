package com.sentiexception.ai.service;

import com.sentiexception.ai.client.DeepSeekClient;
import com.sentiexception.ai.config.DeepSeekProperties;
import com.sentiexception.ai.domain.enums.MessageStatus;
import com.sentiexception.ai.domain.model.DeepSeekMessage;
import com.sentiexception.ai.domain.po.AiConversationPO;
import com.sentiexception.ai.domain.query.ConversationRow;
import com.sentiexception.ai.domain.query.TurnRow;
import com.sentiexception.ai.domain.vo.ConversationVO;
import com.sentiexception.ai.domain.vo.CursorPageVO;
import com.sentiexception.ai.domain.vo.TurnVO;
import com.sentiexception.ai.mapper.AiConversationMapper;
import com.sentiexception.ai.mapper.AiTurnMapper;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.ToLongFunction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AiConversationService {
    private static final String SYSTEM_PROMPT = "你是 Deep Learning 学习助手。请用清晰的步骤帮助学生理解问题。";

    private final AiConversationMapper store;
    private final AiTurnMapper turns;
    private final DeepSeekClient deepSeek;
    private final DeepSeekProperties properties;
    private final TransactionTemplate transaction;

    AiConversationService(AiConversationMapper store, AiTurnMapper turns, DeepSeekClient deepSeek, DeepSeekProperties properties,
                          PlatformTransactionManager transactionManager) {
        this.store = store;
        this.turns = turns;
        this.deepSeek = deepSeek;
        this.properties = properties;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public ConversationVO create(long userId) {
        Instant now = Instant.now();
        var entity = AiConversationPO.builder()
                .userId(userId)
                .createdAtMs(now.toEpochMilli())
                .updatedAtMs(now.toEpochMilli())
                .build();
        store.insert(entity);
        return new ConversationVO(entity.getId(), "新对话", now, now);
    }

    public CursorPageVO<ConversationVO> conversations(long userId, Long beforeId, int limit) {
        return page(store.conversations(userId, cursor(beforeId), checkedLimit(limit) + 1).stream().map(ConversationRow::view).toList(),
                limit, ConversationVO::id, false);
    }

    public CursorPageVO<TurnVO> history(long userId, long conversationId, Long beforeId, int limit) {
        requireOwner(userId, conversationId, false);
        return page(turns.history(conversationId, cursor(beforeId), checkedLimit(limit) + 1,
                System.currentTimeMillis()).stream().map(TurnRow::view).toList(), limit, TurnVO::id, true);
    }

    public TurnVO send(long userId, long conversationId, UUID clientRequestId, String content) {
        if (clientRequestId == null || content == null || content.isBlank() || content.length() > 4000) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        String requestId = clientRequestId.toString();
        String question = content.strip();
        String attemptId = UUID.randomUUID().toString();
        TurnVO turn = Objects.requireNonNull(transaction.execute(status ->
                reserve(userId, conversationId, requestId, question, attemptId)));
        if (turn.status() == MessageStatus.COMPLETED) {
            return turn;
        }

        String answer;
        try {
            answer = deepSeek.complete(messages(conversationId, turn));
        } catch (RuntimeException exception) {
            try {
                finish(userId, conversationId, turn.id(), attemptId, null);
            } catch (RuntimeException updateFailure) {
                exception.addSuppressed(updateFailure);
            }
            throw exception;
        }
        if (!finish(userId, conversationId, turn.id(), attemptId, answer)) {
            TurnVO current = turns.findTurn(conversationId, requestId).map(TurnRow::view).orElseThrow();
            if (current.status() != MessageStatus.COMPLETED) {
                throw new BizException(current.status() == MessageStatus.PENDING
                        ? BizCode.AI_MESSAGE_PENDING : BizCode.AI_UPSTREAM_TIMEOUT);
            }
            return current;
        }
        return turns.findTurn(conversationId, requestId).map(TurnRow::view).orElseThrow();
    }

    private TurnVO reserve(long userId, long conversationId, String requestId, String question, String attemptId) {
        requireOwner(userId, conversationId, true);
        long now = System.currentTimeMillis();
        turns.expirePending(conversationId, now);
        TurnVO existing = turns.findTurn(conversationId, requestId).map(TurnRow::view).orElse(null);
        if (existing != null) {
            if (!existing.question().equals(question)) {
                throw new BizException(BizCode.AI_MESSAGE_CONFLICT);
            }
            if (existing.status() == MessageStatus.COMPLETED) {
                return existing;
            }
        }
        if (!deepSeek.configured()) {
            throw new BizException(BizCode.AI_NOT_CONFIGURED);
        }
        if (turns.hasPending(conversationId)) {
            throw new BizException(BizCode.AI_MESSAGE_PENDING);
        }
        long deadline = now + properties.requestTimeout().plusSeconds(15).toMillis();
        if (existing == null) {
            turns.startTurn(conversationId, requestId, question, attemptId, deadline, now);
        } else {
            turns.retryTurn(existing.id(), attemptId, deadline, now);
        }
        String title = question.split("\\R", 2)[0].strip();
        if (title.codePointCount(0, title.length()) > 80) {
            title = title.substring(0, title.offsetByCodePoints(0, 80));
        }
        store.touch(conversationId, title, now);
        return turns.findTurn(conversationId, requestId).map(TurnRow::view).orElseThrow();
    }

    private boolean finish(long userId, long conversationId, long turnId, String attemptId, String answer) {
        return Boolean.TRUE.equals(transaction.execute(status -> {
            requireOwner(userId, conversationId, true);
            long now = System.currentTimeMillis();
            if (!turns.finishTurn(turnId, attemptId, answer, answer == null ? null : properties.model(), now)) {
                return false;
            }
            store.touch(conversationId, null, now);
            return true;
        }));
    }

    private List<DeepSeekMessage> messages(long conversationId, TurnVO turn) {
        var messages = new ArrayList<DeepSeekMessage>();
        messages.add(new DeepSeekMessage("system", SYSTEM_PROMPT));
        if (properties.contextTurns() > 0) {
            for (TurnVO previous : turns.context(conversationId, turn.id(), properties.contextTurns()).stream().map(TurnRow::view).toList().reversed()) {
                messages.add(new DeepSeekMessage("user", previous.question()));
                messages.add(new DeepSeekMessage("assistant", previous.answer()));
            }
        }
        messages.add(new DeepSeekMessage("user", turn.question()));
        return messages;
    }

    private void requireOwner(long userId, long conversationId, boolean lock) {
        if (store.owns(userId, conversationId, lock).isEmpty()) {
            throw new BizException(BizCode.AI_CONVERSATION_NOT_FOUND);
        }
    }

    private static long cursor(Long beforeId) {
        if (beforeId == null) {
            return Long.MAX_VALUE;
        }
        if (beforeId <= 0) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return beforeId;
    }

    private static int checkedLimit(int limit) {
        if (limit < 1 || limit > 50) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return limit;
    }

    private static <T> CursorPageVO<T> page(List<T> rows, int limit, ToLongFunction<T> id, boolean ascending) {
        Long next = rows.size() > limit ? id.applyAsLong(rows.get(limit - 1)) : null;
        List<T> page = rows.subList(0, Math.min(rows.size(), limit));
        return new CursorPageVO<>(List.copyOf(ascending ? page.reversed() : page), next);
    }
}
