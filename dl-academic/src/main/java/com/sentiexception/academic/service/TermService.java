package com.sentiexception.academic.service;

import com.sentiexception.academic.domain.dto.TermDTO;
import com.sentiexception.academic.domain.po.TermPO;
import com.sentiexception.academic.domain.vo.TermVO;
import com.sentiexception.academic.mapper.TermMapper;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.CurrentUser;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TermService {
    private final TermMapper mapper;
    private final OfferingService offerings;

    public List<TermVO> terms() {
        return mapper.findTerms(CurrentUser.require().schoolId());
    }

    @Transactional
    public TermVO createTerm(TermDTO input) {
        return saveTerm(null, input);
    }

    @Transactional
    public TermVO updateTerm(long termId, TermDTO input) {
        return saveTerm(termId, input);
    }

    private TermVO saveTerm(Long id, TermDTO input) {
        String name = OfferingService.required(input.name(), 128);
        if (input.startDate() == null || input.endDate() == null || input.startDate().isAfter(input.endDate())
                || input.current() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        long school = CurrentUser.require().schoolId();
        mapper.lockSchool(school).orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        if (id != null) {
            offerings.requireTerm(id);
        }
        if (input.current()) {
            mapper.clearCurrentTerm(school);
        }
        try {
            if (id == null) {
                var entity = TermPO.builder()
                        .name(name)
                        .startDate(input.startDate())
                        .endDate(input.endDate())
                        .isCurrent(input.current())
                        .schoolId(school)
                        .build();
                mapper.insert(entity);
                id = entity.getId();
            } else {
                mapper.updateTerm(id, name, input, school);
            }
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "学期名称已存在");
        }
        return new TermVO(id, name, input.startDate(), input.endDate(), input.current());
    }
}
