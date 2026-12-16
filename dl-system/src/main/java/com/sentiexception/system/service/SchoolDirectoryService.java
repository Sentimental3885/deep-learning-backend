package com.sentiexception.system.service;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.system.domain.dto.ClassDTO;
import com.sentiexception.system.domain.dto.MajorDTO;
import com.sentiexception.system.domain.vo.DirectoryAccountVO;
import com.sentiexception.system.domain.vo.MajorVO;
import com.sentiexception.system.domain.vo.SchoolClassVO;
import com.sentiexception.system.mapper.SchoolDirectoryMapper;
import java.util.OptionalLong;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SchoolDirectoryService {
    private final SchoolDirectoryMapper mapper;

    public MajorVO createMajor(long schoolId, MajorDTO input) {
        return saveMajor(schoolId, null, input);
    }

    public MajorVO updateMajor(long schoolId, long majorId, MajorDTO input) {
        return saveMajor(schoolId, majorId, input);
    }

    public SchoolClassVO createClass(long schoolId, ClassDTO input) {
        return saveClass(schoolId, null, input);
    }

    public SchoolClassVO updateClass(long schoolId, long clazzId, ClassDTO input) {
        return saveClass(schoolId, clazzId, input);
    }

    private static String name(String name, int max) {
        if (name == null || name.isBlank() || name.length() > max) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        return name.strip();
    }

    public Page<DirectoryAccountVO> accounts(long schoolId, Integer role, Integer status, String keyword, int page,
                                             int size) {
        requireSchool(schoolId);
        if ((role != null && (role < 0 || role > 3)) || (status != null && status != 0 && status != 1)) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        Page.offset(page, size);
        var result = mapper.accounts(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size),
                schoolId, role, status, "%" + keyword.strip() + "%");
        return new Page<>(result.getRecords(), result.getTotal(), page, size);
    }

    public Page<MajorVO> majors(long schoolId, int page, int size) {
        requireSchool(schoolId);
        Page.offset(page, size);
        var result = mapper.majors(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size),
                schoolId);
        return new Page<>(result.getRecords(), result.getTotal(), page, size);
    }

    public Page<SchoolClassVO> classes(long schoolId, Long majorId, int page, int size) {
        requireSchool(schoolId);
        Page.offset(page, size);
        var result = mapper.classes(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size),
                schoolId, majorId);
        return new Page<>(result.getRecords(), result.getTotal(), page, size);
    }

    private MajorVO saveMajor(long schoolId, Long id, MajorDTO input) {
        requireSchool(schoolId);
        String name = name(input.name(), 128);
        long savedId = write(() -> {
            if (id == null) {
                return OptionalLong.of(mapper.insertMajor(schoolId, name));
            }
            int changed = mapper.updateMajor(schoolId, id, name);
            return changed > 0 || mapper.majorExists(schoolId, id)
                    ? OptionalLong.of(id) : OptionalLong.empty();
        });
        return new MajorVO(savedId, name);
    }

    private SchoolClassVO saveClass(long schoolId, Long id, ClassDTO input) {
        requireSchool(schoolId);
        String name = name(input.name(), 64);
        if (input.enrollmentYear() < 1900 || input.enrollmentYear() > 9999) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        if (!mapper.majorExists(schoolId, input.majorId())) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
        long savedId = write(() -> {
            if (id == null) {
                return OptionalLong.of(mapper.insertClass(schoolId, input, name));
            }
            int changed = mapper.updateClass(schoolId, id, input, name);
            return changed > 0 || mapper.classExists(schoolId, id)
                    ? OptionalLong.of(id) : OptionalLong.empty();
        });
        return new SchoolClassVO(savedId, input.majorId(), name, input.enrollmentYear());
    }

    private long write(Supplier<OptionalLong> operation) {
        try {
            return operation.get().orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
        } catch (DuplicateKeyException exception) {
            throw new BizException(BizCode.BUSINESS_CONFLICT, "组织记录已存在");
        }
    }

    private void requireSchool(long schoolId) {
        var actor = CurrentUser.require();
        if (actor.role() != Role.SUPER_ADMIN && actor.schoolId() != schoolId) {
            throw new BizException(BizCode.FORBIDDEN);
        }
        if (!mapper.schoolExists(schoolId)) {
            throw new BizException(BizCode.RESOURCE_NOT_FOUND);
        }
    }
}
