package com.sentiexception.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.learning.domain.po.TodoPO;
import com.sentiexception.learning.domain.query.TodoRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TodoMapper extends BaseMapper<TodoPO> {

    Long countTodos(@Param("user") long user);

    List<TodoRow> findTodos(@Param("user") long user, @Param("size") int size, @Param("offset") long offset);

    Long countIncomplete(@Param("user") long user);

    int updateTodo(@Param("id") long id, @Param("user") long user, @Param("completed") boolean completed);

    Optional<TodoRow> findTodo(@Param("user") long user, @Param("id") long id);
}
