package com.sentiexception.learning.controller;

import com.sentiexception.common.auth.Role;
import com.sentiexception.common.result.Page;
import com.sentiexception.common.result.Result;
import com.sentiexception.framework.annotation.RequireRole;
import com.sentiexception.learning.domain.dto.CapacityDTO;
import com.sentiexception.learning.domain.dto.NoteDTO;
import com.sentiexception.learning.domain.dto.NotebookDTO;
import com.sentiexception.learning.domain.dto.PlanDTO;
import com.sentiexception.learning.domain.dto.TodoChangeDTO;
import com.sentiexception.learning.domain.dto.TodoDTO;
import com.sentiexception.learning.domain.vo.CalendarDayVO;
import com.sentiexception.learning.domain.vo.CapacityVO;
import com.sentiexception.learning.domain.vo.NoteVO;
import com.sentiexception.learning.domain.vo.NotebookVO;
import com.sentiexception.learning.domain.vo.PlanVO;
import com.sentiexception.learning.domain.vo.TodoChangeVO;
import com.sentiexception.learning.domain.vo.TodoPageVO;
import com.sentiexception.learning.domain.vo.TodoVO;
import com.sentiexception.learning.service.LearningPlanService;
import com.sentiexception.learning.service.NoteService;
import com.sentiexception.learning.service.NotebookService;
import com.sentiexception.learning.service.TodoService;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/learning")
@RequiredArgsConstructor
public class LearningCenterController {
    private final LearningPlanService plans;
    private final NoteService notes;
    private final NotebookService notebooks;
    private final TodoService todos;

    @RequireRole(Role.STUDENT)
    @GetMapping("/calendar")
    public Result<List<CalendarDayVO>> calendar(@RequestParam(required = false) LocalDate weekStart) {
        return Result.success(plans.calendar(weekStart));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/plans")
    public Result<PlanVO> createPlan(@RequestBody PlanDTO input) {
        return Result.success(plans.createPlan(input));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/day-capacity")
    public Result<CapacityVO> capacity() {
        return Result.success(plans.capacity());
    }

    @RequireRole(Role.STUDENT)
    @PutMapping("/day-capacity")
    public Result<CapacityVO> saveCapacity(@RequestBody CapacityDTO request) {
        return Result.success(plans.saveCapacity(request));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/todos")
    public Result<TodoPageVO> listTodos(@RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return Result.success(todos.listTodos(page, size));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/todos")
    public Result<TodoVO> createTodo(@RequestBody TodoDTO request) {
        return Result.success(todos.createTodo(request));
    }

    @RequireRole(Role.STUDENT)
    @PatchMapping("/todos/{todoId}")
    public Result<TodoChangeVO> updateTodo(@PathVariable long todoId, @RequestBody TodoChangeDTO request) {
        return Result.success(todos.updateTodo(todoId, request));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/notebooks")
    public Result<Page<NotebookVO>> notebooks(@RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return Result.success(notebooks.notebooks(page, size));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/notebooks")
    public Result<NotebookVO> createNotebook(@RequestBody NotebookDTO input) {
        return Result.success(notebooks.createNotebook(input));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/notebooks/{notebookId}/notes")
    public Result<Page<NoteVO>> notes(@PathVariable long notebookId, @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "20") int size) {
        return Result.success(notes.notes(notebookId, page, size));
    }

    @RequireRole(Role.STUDENT)
    @PostMapping("/notebooks/{notebookId}/notes")
    public Result<NoteVO> createNote(@PathVariable long notebookId, @RequestBody NoteDTO input) {
        return Result.success(notes.createNote(notebookId, input));
    }

    @RequireRole(Role.STUDENT)
    @GetMapping("/notebooks/{notebookId}/notes/{noteId}")
    public Result<NoteVO> getNote(@PathVariable long notebookId, @PathVariable long noteId) {
        return Result.success(notes.getNote(notebookId, noteId));
    }

    @RequireRole(Role.STUDENT)
    @PutMapping("/notebooks/{notebookId}/notes/{noteId}")
    public Result<NoteVO> saveNote(@PathVariable long notebookId, @PathVariable long noteId, @RequestBody NoteDTO input) {
        return Result.success(notes.saveNote(notebookId, noteId, input));
    }
}
