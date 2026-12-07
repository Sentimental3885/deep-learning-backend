package com.sentiexception.ai;

import com.sentiexception.ai.AiConversationStore.Conversation;
import com.sentiexception.ai.AiConversationStore.Status;
import com.sentiexception.ai.AiConversationStore.Turn;
import com.sentiexception.ai.DeepSeekClient.Message;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.ToLongFunction;

@Service
class AiConversationService {
    private static final String SYSTEM_PROMPT = "你是 Deep Learning 学习助手。请用清晰的步骤帮助学生理解问题。";

    private final AiConversationStore store;
    private final DeepSeekClient deepSeek;
    private final DeepSeekProperties properties;
    private final TransactionTemplate transaction;

    AiConversationService(AiConversationStore store, DeepSeekClient deepSeek, DeepSeekProperties properties,
                          PlatformTransactionManager transactionManager) {
        this.store = store;
        this.deepSeek = deepSeek;
        this.properties = properties;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    Conversation create(long userId) {
        return store.create(userId, Instant.now());
    }

    CursorPage<Conversation> conversations(long userId, Long beforeId, int limit) {
        return page(store.conversations(userId, cursor(beforeId), checkedLimit(limit) + 1),
                limit, Conversation::id, false);
    }

    CursorPage<Turn> history(long userId, long conversationId, Long beforeId, int limit) {
        requireOwner(userId, conversationId, false);
        return page(store.history(conversationId, cursor(beforeId), checkedLimit(limit) + 1,
                System.currentTimeMillis()), limit, Turn::id, true);
    }

    Turn send(long userId, long conversationId, UUID clientRequestId, String content) {
        if (clientRequestId == null || content == null || content.isBlank() || content.length() > 4000) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        String requestId = clientRequestId.toString();
        String question = content.strip();
        String attemptId = UUID.randomUUID().toString();
        Turn turn = Objects.requireNonNull(transaction.execute(status ->
                reserve(userId, conversationId, requestId, question, attemptId)));
        if (turn.status() == Status.COMPLETED) {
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
            Turn current = store.findTurn(conversationId, requestId).orElseThrow();
            if (current.status() != Status.COMPLETED) {
                throw new BizException(current.status() == Status.PENDING
                        ? BizCode.AI_MESSAGE_PENDING : BizCode.AI_UPSTREAM_TIMEOUT);
            }
            return current;
        }
        return store.findTurn(conversationId, requestId).orElseThrow();
    }

    private Turn reserve(long userId, long conversationId, String requestId, String question, String attemptId) {
        requireOwner(userId, conversationId, true);
        long now = System.currentTimeMillis();
        store.expirePending(conversationId, now);
        Turn existing = store.findTurn(conversationId, requestId).orElse(null);
        if (existing != null) {
            if (!existing.question().equals(question)) {
                throw new BizException(BizCode.AI_MESSAGE_CONFLICT);
            }
            if (existing.status() == Status.COMPLETED) {
                return existing;
            }
        }
        if (!deepSeek.configured()) {
            throw new BizException(BizCode.AI_NOT_CONFIGURED);
        }
        if (store.hasPending(conversationId)) {
            throw new BizException(BizCode.AI_MESSAGE_PENDING);
        }
        long deadline = now + properties.requestTimeout().plusSeconds(15).toMillis();
        if (existing == null) {
            store.startTurn(conversationId, requestId, question, attemptId, deadline, now);
        } else {
            store.retryTurn(existing.id(), attemptId, deadline, now);
        }
        String title = question.split("\\R", 2)[0].strip();
        if (title.codePointCount(0, title.length()) > 80) {
            title = title.substring(0, title.offsetByCodePoints(0, 80));
        }
        store.touch(conversationId, title, now);
        return store.findTurn(conversationId, requestId).orElseThrow();
    }

    private boolean finish(long userId, long conversationId, long turnId, String attemptId, String answer) {
        return Boolean.TRUE.equals(transaction.execute(status -> {
            requireOwner(userId, conversationId, true);
            long now = System.currentTimeMillis();
            if (!store.finishTurn(turnId, attemptId, answer, answer == null ? null : properties.model(), now)) {
                return false;
            }
            store.touch(conversationId, null, now);
            return true;
        }));
    }

    private List<Message> messages(long conversationId, Turn turn) {
        var messages = new ArrayList<Message>();
        messages.add(new Message("system", SYSTEM_PROMPT));
        if (properties.contextTurns() > 0) {
            for (Turn previous : store.context(conversationId, turn.id(), properties.contextTurns()).reversed()) {
                messages.add(new Message("user", previous.question()));
                messages.add(new Message("assistant", previous.answer()));
            }
        }
        messages.add(new Message("user", turn.question()));
        return messages;
    }

    private void requireOwner(long userId, long conversationId, boolean lock) {
        if (!store.owns(userId, conversationId, lock)) {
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

    private static <T> CursorPage<T> page(List<T> rows, int limit, ToLongFunction<T> id, boolean ascending) {
        Long next = rows.size() > limit ? id.applyAsLong(rows.get(limit - 1)) : null;
        List<T> page = rows.subList(0, Math.min(rows.size(), limit));
        return new CursorPage<>(List.copyOf(ascending ? page.reversed() : page), next);
    }

    record CursorPage<T>(List<T> items, Long nextBeforeId) {
    }
}
