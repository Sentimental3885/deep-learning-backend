package com.sentiexception.interaction.controller;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import com.sentiexception.interaction.domain.dto.FaqDTO;
import com.sentiexception.interaction.domain.dto.QuestionDTO;
import com.sentiexception.interaction.domain.dto.ReplyDTO;
import com.sentiexception.interaction.domain.enums.QuestionStatus;
import com.sentiexception.interaction.domain.vo.FaqVO;
import com.sentiexception.interaction.domain.vo.QuestionVO;
import com.sentiexception.interaction.service.CourseDiscussionService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/academic/offerings/{offeringId}")
@RequiredArgsConstructor
public class CourseDiscussionController {
    private final CourseDiscussionService service;

    @GetMapping("/questions")
    public Result<Page<QuestionVO>> questions(@PathVariable long offeringId, @RequestParam(required = false) QuestionStatus status,
                                              @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return Result.success(service.questions(offeringId, status, page, size));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/questions")
    public Result<QuestionVO> createQuestion(@PathVariable long offeringId, @RequestBody QuestionDTO input) {
        return Result.success(service.createQuestion(offeringId, input));
    }

    @GetMapping("/questions/{questionId}")
    public Result<QuestionVO> getQuestion(@PathVariable long offeringId, @PathVariable long questionId) {
        return Result.success(service.getQuestion(offeringId, questionId));
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/questions/{questionId}/reply")
    public Result<QuestionVO> reply(@PathVariable long offeringId, @PathVariable long questionId,
                                    @RequestBody ReplyDTO input) {
        return Result.success(service.reply(offeringId, questionId, input));
    }

    @GetMapping("/faqs")
    public Result<List<FaqVO>> faqs(@PathVariable long offeringId) {
        return Result.success(service.faqs(offeringId));
    }

    @RequireRole(Role.TEACHER)
    @PostMapping("/faqs")
    public Result<FaqVO> createFaq(@PathVariable long offeringId, @RequestBody FaqDTO input) {
        return Result.success(service.createFaq(offeringId, input));
    }

    @RequireRole(Role.TEACHER)
    @PutMapping("/faqs/{faqId}")
    public Result<FaqVO> updateFaq(@PathVariable long offeringId, @PathVariable long faqId, @RequestBody FaqDTO input) {
        return Result.success(service.updateFaq(offeringId, faqId, input));
    }
}
