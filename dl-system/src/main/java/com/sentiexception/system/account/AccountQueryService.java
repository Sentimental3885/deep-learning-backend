package com.sentiexception.system.account;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.function.Supplier;

@Service
public class AccountQueryService {
    private final UserMapper users;
    private final SchoolMapper schools;

    public AccountQueryService(UserMapper users, SchoolMapper schools) {
        this.users = users;
        this.schools = schools;
    }

    public Credentials findCredentials(long schoolId, String stid) {
        return query(() -> users.findCredentials(schoolId, stid));
    }

    public Account findAccount(long userId) {
        return query(() -> users.findAccount(userId));
    }

    public List<SchoolOption> schoolOptions() {
        return query(schools::findOptions);
    }

    private static <T> T query(Supplier<T> operation) {
        try {
            return operation.get();
        } catch (DataAccessException exception) {
            throw new BizException(BizCode.AUTH_UNAVAILABLE, exception);
        }
    }

    public record Account(long userId, long schoolId, String stid, int role, int status,
                          long authVersion, boolean mustChangePassword) {
        public boolean enabled() {
            return status == 0;
        }

        public Role accountRole() {
            return Role.fromCode(role);
        }
    }

    public record Credentials(long userId, long schoolId, String stid, int role, int status,
                              long authVersion, boolean mustChangePassword, String passwordHash) {
        public Account account() {
            return new Account(userId, schoolId, stid, role, status, authVersion, mustChangePassword);
        }

        @Override
        public String toString() {
            return "Credentials[userId=" + userId + "]";
        }
    }

    public record SchoolOption(long id, String schoolName) {
    }
}
