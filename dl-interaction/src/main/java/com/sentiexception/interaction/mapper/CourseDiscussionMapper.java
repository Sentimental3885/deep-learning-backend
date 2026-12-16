package com.sentiexception.interaction.mapper;

import com.sentiexception.common.result.GeneratedKey;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.interaction.domain.enums.QuestionStatus;
import com.sentiexception.interaction.domain.query.QuestionRow;
import com.sentiexception.interaction.domain.vo.FaqVO;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CourseDiscussionMapper {

    int insertQuestionWithKey(
            @Param("offeringId") long offeringId,
            @Param("actor") LoginPrincipal actor,
            @Param("title") String title,
            @Param("description") String description,
            @Param("now") long now,
            @Param("key") GeneratedKey key);

    default long insertQuestion(long offeringId, LoginPrincipal actor, String title, String description, long now) {
        var key = new GeneratedKey();
        insertQuestionWithKey(offeringId, actor, title, description, now, key);
        return key.getId();
    }

    int reply(
            @Param("questionId") long questionId,
            @Param("text") String text,
            @Param("actor") LoginPrincipal actor,
            @Param("now") long now);

    List<FaqVO> findFaqs(@Param("offeringId") long offeringId);

    int insertFaqWithKey(
            @Param("offeringId") long offeringId,
            @Param("title") String title,
            @Param("answer") String answer,
            @Param("order") int order,
            @Param("key") GeneratedKey key);

    default long insertFaq(long offeringId, String title, String answer, int order) {
        var key = new GeneratedKey();
        insertFaqWithKey(offeringId, title, answer, order, key);
        return key.getId();
    }

    int updateFaq(
            @Param("faqId") Long faqId,
            @Param("offeringId") long offeringId,
            @Param("title") String title,
            @Param("answer") String answer,
            @Param("order") int order);

    Optional<Long> findFaq(@Param("faqId") Long faqId, @Param("offeringId") long offeringId);

    Optional<QuestionRow> findQuestion(
            @Param("lock") boolean lock,
            @Param("offeringId") long offeringId,
            @Param("id") long id);

    Long countQuestions(@Param("status") QuestionStatus status, @Param("offeringId") long offeringId);

    List<QuestionRow> findQuestions(
            @Param("status") QuestionStatus status,
            @Param("offeringId") long offeringId,
            @Param("size") int size,
            @Param("offset") long offset);
}
