package com.sentiexception.academic.controller;

import com.sentiexception.academic.domain.dto.ScheduleDTO;
import com.sentiexception.academic.domain.vo.ScheduleVO;
import com.sentiexception.academic.domain.vo.TimetableVO;
import com.sentiexception.academic.service.ScheduleService;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/academic")
@RequiredArgsConstructor
public class ScheduleController {
    private final ScheduleService service;

    @RequireRole({Role.TEACHER, Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @GetMapping("/offerings/{offeringId}/schedule")
    public Result<ScheduleVO> schedule(@PathVariable long offeringId) {
        return Result.success(service.schedule(offeringId));
    }

    @RequireRole({Role.TEACHER, Role.SCHOOL_ADMIN, Role.SUPER_ADMIN})
    @PutMapping("/offerings/{offeringId}/schedule")
    public Result<ScheduleVO> save(@PathVariable long offeringId, @RequestBody ScheduleDTO input) {
        return Result.success(service.save(offeringId, input));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/my-timetable")
    public Result<TimetableVO> timetable(@RequestParam long termId, @RequestParam LocalDate weekStart) {
        return Result.success(service.timetable(termId, weekStart));
    }
}
