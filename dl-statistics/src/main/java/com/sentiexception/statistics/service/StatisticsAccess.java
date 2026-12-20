package com.sentiexception.statistics.service;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.framework.context.CurrentUser;
public final class StatisticsAccess {
    private StatisticsAccess() {}
    public static void requireSuperAdmin() {
        if (CurrentUser.require().role() != Role.SUPER_ADMIN) throw new BizException(BizCode.FORBIDDEN);
    }
}
