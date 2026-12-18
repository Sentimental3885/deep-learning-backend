package com.sentiexception.assignment.service;

import com.sentiexception.assignment.domain.po.GroupArtifactPO;
import com.sentiexception.assignment.domain.query.CourseworkGroupRow;
import com.sentiexception.assignment.mapper.GroupArtifactMapper;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.file.service.BusinessFileService;
import com.sentiexception.framework.context.CurrentUser;
import com.sentiexception.framework.context.LoginPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GroupArtifactServiceTests {
    private final GroupArtifactMapper mapper = mock(GroupArtifactMapper.class);
    private final GroupCourseworkService groups = mock(GroupCourseworkService.class);
    private final BusinessFileService files = mock(BusinessFileService.class);
    private final GroupArtifactService service = new GroupArtifactService(mapper, groups, mock(GroupTaskService.class), files);

    @BeforeEach
    void workspace() {
        when(groups.workspace(1, 2, 3, false, true)).thenReturn(new CourseworkGroupRow(3, "一组", 10L));
    }

    @AfterEach
    void clearUser() {
        CurrentUser.clear();
    }

    private void prepare(long user, long group) {
        CurrentUser.set(new LoginPrincipal(user, 1, Role.STUDENT, "test", 0, false));
        when(mapper.selectById(4L)).thenReturn(GroupArtifactPO.builder()
                .id(4L).groupId(group).uploaderUserId(20L).uploadId(5L).build());
    }

    @ParameterizedTest
    @ValueSource(longs = {10, 20})
    void leaderOrUploaderCanRemove(long user) {
        prepare(user, 3);
        service.removeArtifact(1, 2, 3, 4);
        verify(mapper).deleteById(4L);
        verify(files).release(5L);
    }

    @ParameterizedTest
    @CsvSource({"30,3,false,FORBIDDEN", "10,9,false,RESOURCE_NOT_FOUND",
            "10,3,true,BUSINESS_CONFLICT", "20,3,true,BUSINESS_CONFLICT"})
    void rejectionPreservesArtifactAndUpload(long user, long group, boolean submitted, BizCode expected) {
        prepare(user, group);
        when(mapper.isSubmitted(5L)).thenReturn(submitted);
        var error = assertThrows(BizException.class, () -> service.removeArtifact(1, 2, 3, 4));
        assertEquals(expected, error.getBizCode());
        verify(mapper, never()).deleteById(4L);
        verifyNoInteractions(files);
    }
}
