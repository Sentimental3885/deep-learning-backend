package com.sentiexception.interaction.service;

import com.sentiexception.academic.service.OfferingAccessService;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.interaction.domain.dto.FaqDTO;
import com.sentiexception.interaction.domain.dto.QuestionDTO;
import com.sentiexception.interaction.domain.dto.ReplyDTO;
import com.sentiexception.interaction.domain.enums.QuestionStatus;
import com.sentiexception.interaction.domain.query.QuestionRow;
import com.sentiexception.interaction.domain.vo.FaqVO;
import com.sentiexception.interaction.domain.vo.QuestionVO;
import com.sentiexception.interaction.mapper.CourseDiscussionMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CourseDiscussionService {
    private final CourseDiscussionMapper mapper;
    private final OfferingAccessService access;
    private final NotificationService notifications;

    public Page<QuestionVO> questions(long offeringId, QuestionStatus status, int page, int size) {
        access.requireMember(CurrentUser.require(), offeringId);
        long offset = Page.offset(page, size);
        long count = mapper.countQuestions(status, offeringId);
        var items = mapper.findQuestions(status, offeringId, size, offset).stream().map(QuestionRow::view).toList();
        return new Page<>(items, count, page, size);
    }

    public QuestionVO createQuestion(long offeringId, QuestionDTO input) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        long id = mapper.insertQuestion(offeringId, actor, requireText(input.title(), 128), requireText(input.description(), 8000), System.currentTimeMillis());
        return question(offeringId, id, false).view();
    }

    public QuestionVO getQuestion(long offeringId, long questionId) {
        access.requireMember(CurrentUser.require(), offeringId);
        return question(offeringId, questionId, false).view();
    }

    @Transactional
    public QuestionVO reply(long offeringId, long questionId, ReplyDTO input) {
        var actor = CurrentUser.require();
        access.requireManager(actor, offeringId, true);
        var old = question(offeringId, questionId, true);
        String text = requireText(input.content(), 8000);
        if (text.equals(old.reply())) {
            return old.view();
        }
        long now = System.currentTimeMillis();
        mapper.reply(questionId, text, actor, now);
        if (old.repliedAtMs() == null) {
            notifications.questionReplied(old.userId(), offeringId, questionId, old.title(), now);
        }
        return question(offeringId, questionId, false).view();
    }

    public List<FaqVO> faqs(long offeringId) {
        access.requireMember(CurrentUser.require(), offeringId);
        return mapper.findFaqs(offeringId);
    }

    @Transactional
    public FaqVO createFaq(long offeringId, FaqDTO input) {
        return saveFaq(offeringId, null, input);
    }

    @Transactional
    public FaqVO updateFaq(long offeringId, long faqId, FaqDTO input) {
        return saveFaq(offeringId, faqId, input);
    }

    private FaqVO saveFaq(long offeringId, Long faqId, FaqDTO input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        String title = requireText(input.title(), 128);
        String answer = requireText(input.answer(), 8000);
        int order = input.sortOrder() == null ? 0 : input.sortOrder();
        if (faqId == null) {
            faqId = mapper.insertFaq(offeringId, title, answer, order);
        } else if (mapper.updateFaq(faqId, offeringId, title, answer, order) == 0) {
            mapper.findFaq(faqId, offeringId)
                    .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        }
        return new FaqVO(faqId, title, answer, order);
    }

    private QuestionRow question(long offeringId, long id, boolean lock) {
        return mapper.findQuestion(lock, offeringId, id)
                .orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    static String requireText(String text, int max) {
        if (text == null || text.isBlank() || text.length() > max) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return text.strip();
    }
}
