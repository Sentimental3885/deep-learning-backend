package com.sentiexception.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.framework.context.LoginPrincipal;
import com.sentiexception.learning.domain.dto.CapacityDTO;
import com.sentiexception.learning.domain.po.LearningPlanPO;
import com.sentiexception.learning.domain.vo.CapacityVO;
import com.sentiexception.learning.domain.vo.PlanVO;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LearningPlanMapper extends BaseMapper<LearningPlanPO> {

    List<PlanVO> findPlans(@Param("actor") LoginPrincipal actor, @Param("monday") LocalDate monday);

    int saveCapacity(@Param("request") CapacityDTO request, @Param("userId") long userId);

    Optional<CapacityVO> findCapacity(@Param("user") long user);
}
