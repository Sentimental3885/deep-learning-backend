package com.sentiexception.ai.controller;

import com.sentiexception.ai.domain.dto.SendMessageDTO;
import com.sentiexception.ai.domain.vo.ConversationVO;
import com.sentiexception.ai.domain.vo.CursorPageVO;
import com.sentiexception.ai.domain.vo.TurnVO;
import com.sentiexception.ai.service.AiConversationService;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import com.sentiexception.framework.context.CurrentUser;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiConversationController {
    private final AiConversationService conversations;

    @RequireRole(Role.STUDENT)
    @GetMapping("/quick-prompts")
    public Result<List<String>> quickPrompts() {
        return Result.success(List.of("帮我解释一个知识点", "帮我制定复习计划", "给我一道用于自测的练习题"));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/conversations")
    public Result<ConversationVO> create() {
        return Result.success(conversations.create(CurrentUser.require().userId()));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/conversations")
    public Result<CursorPageVO<ConversationVO>> list(@RequestParam(required = false) Long beforeId,
                                                     @RequestParam(defaultValue = "20") int limit) {
        return Result.success(conversations.conversations(CurrentUser.require().userId(), beforeId, limit));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/conversations/{conversationId}/messages")
    public Result<CursorPageVO<TurnVO>> history(@PathVariable long conversationId, @RequestParam(required = false) Long beforeId,
                                                @RequestParam(defaultValue = "20") int limit) {
        return Result.success(conversations.history(CurrentUser.require().userId(), conversationId, beforeId, limit));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/conversations/{conversationId}/messages")
    public Result<TurnVO> send(@PathVariable long conversationId, @RequestBody SendMessageDTO request) {
        return Result.success(conversations.send(CurrentUser.require().userId(), conversationId,
                request.clientRequestId(), request.content()));
    }
}
