package com.sentiexception.system.service;

import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.system.domain.model.AccountSnapshot;
import com.sentiexception.system.domain.query.AccountCredentialsRow;
import com.sentiexception.system.domain.query.AccountProfileRow;
import com.sentiexception.system.domain.vo.SchoolOptionVO;
import com.sentiexception.system.mapper.SchoolMapper;
import com.sentiexception.system.mapper.UserMapper;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccountQueryService {
    private final UserMapper users;
    private final SchoolMapper schools;

    public AccountCredentialsRow findCredentials(long schoolId, String stid) {
        return query(() -> users.findCredentials(schoolId, stid));
    }

    public AccountSnapshot findAccount(long userId) {
        return query(() -> users.findAccount(userId));
    }

    public AccountSnapshot findRecoveryAccount(long schoolId, String stid, String email) {
        return query(() -> users.findRecoveryAccount(schoolId, stid, email));
    }

    public AccountProfileRow findProfile(AccountSnapshot account) {
        var profile = query(() -> users.findProfile(account.userId(), account.schoolId()));
        return profile == null ? new AccountProfileRow(null, null, null, false, null, null) : profile;
    }

    public List<SchoolOptionVO> schoolOptions() {
        return query(schools::findOptions);
    }

    private static <T> T query(Supplier<T> operation) {
        try {
            return operation.get();
        } catch (DataAccessException exception) {
            throw new BizException(BizCode.AUTH_UNAVAILABLE, exception);
        }
    }
}
