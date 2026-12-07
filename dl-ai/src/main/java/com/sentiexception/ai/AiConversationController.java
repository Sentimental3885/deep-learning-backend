package com.sentiexception.ai;

import com.sentiexception.ai.AiConversationService.CursorPage;
import com.sentiexception.ai.AiConversationStore.Conversation;
import com.sentiexception.ai.AiConversationStore.Turn;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.auth.CurrentUser;
import com.sentiexception.framework.auth.RequireRole;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/ai")
class AiConversationController {
    private final AiConversationService conversations;

    AiConversationController(AiConversationService conversations) {
        this.conversations = conversations;
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/quick-prompts")
    Result<List<String>> quickPrompts() {
        return Result.success(List.of("帮我解释一个知识点", "帮我制定复习计划", "给我一道用于自测的练习题"));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/conversations")
    Result<Conversation> create() {
        return Result.success(conversations.create(CurrentUser.require().userId()));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/conversations")
    Result<CursorPage<Conversation>> list(@RequestParam(required = false) Long beforeId,
                                          @RequestParam(defaultValue = "20") int limit) {
        return Result.success(conversations.conversations(CurrentUser.require().userId(), beforeId, limit));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/conversations/{conversationId}/messages")
    Result<CursorPage<Turn>> history(@PathVariable long conversationId, @RequestParam(required = false) Long beforeId,
                                    @RequestParam(defaultValue = "20") int limit) {
        return Result.success(conversations.history(CurrentUser.require().userId(), conversationId, beforeId, limit));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/conversations/{conversationId}/messages")
    Result<Turn> send(@PathVariable long conversationId, @RequestBody SendMessage request) {
        return Result.success(conversations.send(CurrentUser.require().userId(), conversationId,
                request.clientRequestId(), request.content()));
    }

    record SendMessage(UUID clientRequestId, String content) {
    }
}
