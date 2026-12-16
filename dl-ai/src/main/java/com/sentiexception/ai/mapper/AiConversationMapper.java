package com.sentiexception.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.ai.domain.po.AiConversationPO;
import com.sentiexception.ai.domain.query.ConversationRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AiConversationMapper extends BaseMapper<AiConversationPO> {

    List<ConversationRow> conversations(
            @Param("userId") long userId,
            @Param("beforeId") long beforeId,
            @Param("limit") int limit);

    Optional<Long> owns(
            @Param("userId") long userId,
            @Param("conversationId") long conversationId,
            @Param("lock") boolean lock);

    void touch(@Param("conversationId") long conversationId, @Param("title") String title, @Param("now") long now);
}
