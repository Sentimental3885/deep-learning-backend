package com.sentiexception.statistics.controller;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import com.sentiexception.statistics.domain.vo.*;
import com.sentiexception.statistics.service.DashboardService;
import com.sentiexception.statistics.service.RuntimeStatisticsService;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboard;
    private final RuntimeStatisticsService runtime;

    @RequireRole(Role.SUPER_ADMIN)
    @GetMapping("/overview")
    public Result<OverviewVO> overview(@RequestParam(required=false) Long schoolId) {
        return Result.success(dashboard.overview(schoolId));
    }
    @RequireRole(Role.SUPER_ADMIN)
    @GetMapping("/trends")
    public Result<TrendsVO> trends(@RequestParam(required=false) Long schoolId,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.success(dashboard.trends(schoolId,startDate,endDate));
    }
    @RequireRole(Role.SUPER_ADMIN)
    @GetMapping("/distributions")
    public Result<DistributionVO> distributions(@RequestParam(required=false) Long schoolId) {
        return Result.success(dashboard.distributions(schoolId));
    }
    @RequireRole(Role.SUPER_ADMIN)
    @GetMapping("/schools")
    public Result<SchoolsVO> schools(@RequestParam(defaultValue="1") int page,
            @RequestParam(defaultValue="10") int size, @RequestParam(defaultValue="userCount") String sortBy) {
        return Result.success(dashboard.schools(page,size,sortBy));
    }
    @RequireRole(Role.SUPER_ADMIN)
    @GetMapping("/resources")
    public Result<ResourcesVO> resources(@RequestParam(required=false) Long schoolId) {
        return Result.success(dashboard.resources(schoolId));
    }
    @RequireRole(Role.SUPER_ADMIN)
    @GetMapping("/runtime")
    public Result<RuntimeVO> runtime() {
        return Result.success(runtime.snapshot());
    }
}
