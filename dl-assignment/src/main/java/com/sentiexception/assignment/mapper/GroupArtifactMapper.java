package com.sentiexception.assignment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.assignment.domain.po.GroupArtifactPO;
import com.sentiexception.assignment.domain.query.ArtifactRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GroupArtifactMapper extends BaseMapper<GroupArtifactPO> {

    Long countArtifacts(@Param("groupId") long groupId);

    List<ArtifactRow> findArtifacts(
            @Param("groupId") long groupId,
            @Param("size") int size,
            @Param("offset") long offset);
}
