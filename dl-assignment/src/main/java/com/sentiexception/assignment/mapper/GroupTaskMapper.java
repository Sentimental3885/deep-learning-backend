package com.sentiexception.assignment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.assignment.domain.dto.TaskAssigneeDTO;
import com.sentiexception.assignment.domain.dto.TaskStatusDTO;
import com.sentiexception.assignment.domain.po.GroupTaskPO;
import com.sentiexception.assignment.domain.vo.TaskVO;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GroupTaskMapper extends BaseMapper<GroupTaskPO> {

    List<TaskVO> findTasks(@Param("groupId") long groupId);

    int assignTask(@Param("input") TaskAssigneeDTO input, @Param("taskId") long taskId);

    int updateStatus(@Param("taskId") long taskId, @Param("input") TaskStatusDTO input);

    Optional<TaskVO> findTask(@Param("taskId") long taskId, @Param("groupId") long groupId);
}
