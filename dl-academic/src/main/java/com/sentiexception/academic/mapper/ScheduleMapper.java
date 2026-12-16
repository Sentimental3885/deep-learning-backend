package com.sentiexception.academic.mapper;

import com.sentiexception.academic.domain.query.TermDates;
import com.sentiexception.academic.domain.query.TimetableRow;
import com.sentiexception.academic.domain.vo.ScheduleSlotVO;
import com.sentiexception.framework.context.LoginPrincipal;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ScheduleMapper {

    List<ScheduleSlotVO> findSlots(@Param("offeringId") long offeringId);

    int deleteSlots(@Param("offeringId") long offeringId);

    int insertSlot(@Param("offeringId") long offeringId, @Param("slot") ScheduleSlotVO slot);

    List<TimetableRow> findTimetable(
            @Param("actor") LoginPrincipal actor,
            @Param("termId") long termId,
            @Param("week") long week);

    Optional<TermDates> findTerm(@Param("termId") long termId, @Param("schoolId") long schoolId);
}
