package com.rin.sagasia.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.work.*;
import com.rin.sagasia.enums.WorkTaskStatus;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.DailyUpdateService;
import com.rin.sagasia.service.WorkImportService;
import com.rin.sagasia.service.WorkProjectService;
import com.rin.sagasia.service.WorkTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The Work Plan module (SPEC.md, section 12): for everyone signed in, leave-only users included. */
@RestController
@RequestMapping("/api/work")
@RequiredArgsConstructor
@Tag(name = "Work Plan", description = "Daily updates, the daily call, tasks and projects")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("isAuthenticated()")
public class WorkPlanController {

    private final DailyUpdateService updateService;
    private final WorkTaskService taskService;
    private final WorkProjectService projectService;
    private final WorkImportService importService;
    private final ObjectMapper objectMapper;

    // ------------------------------------------------------------------ daily updates

    @GetMapping("/updates/me")
    @Operation(summary = "My Day", description = "My update for a date (default today), my leave, and my previous update.")
    public MyDayResponse myDay(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                               @AuthenticationPrincipal UserPrincipal principal) {
        return updateService.myDay(date, principal);
    }

    @PutMapping("/updates/me")
    @Operation(summary = "Save my update", description = "Replaces my update for the date. Lines may start with a project code, e.g. \"AB: …\". Empty lists remove the update.")
    public MyDayResponse saveMine(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                  @RequestBody DailyUpdateRequest request,
                                  @AuthenticationPrincipal UserPrincipal principal) {
        return updateService.saveMine(date, request, principal);
    }

    @GetMapping("/updates/day")
    @Operation(summary = "Daily Call", description = "Everyone in the call for a date: Updated, Not updated yet or On leave.")
    public DailyCallResponse day(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                 @AuthenticationPrincipal UserPrincipal principal) {
        return updateService.day(date, principal);
    }

    @GetMapping("/updates/grid")
    @Operation(summary = "Week grid", description = "People × working days, up to 62 days.")
    public GridResponse grid(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                             @AuthenticationPrincipal UserPrincipal principal) {
        return updateService.grid(from, to, principal);
    }

    @GetMapping("/updates/grid/export")
    @Operation(summary = "Export the grid to Excel", description = "The tracker's layout: a date over Completed / Current and Upcoming Tasks.")
    public ResponseEntity<byte[]> exportGrid(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        byte[] file = updateService.exportGrid(from, to, principal);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("work-plan-" + from + "-to-" + to + ".xlsx", StandardCharsets.UTF_8).build().toString())
                .body(file);
    }

    @GetMapping("/updates/search")
    @Operation(summary = "Search update lines", description = "q matches the line and the person's name. Newest first.")
    public Page<UpdateLineResult> search(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) UUID userId,
                                         @RequestParam(required = false) UUID projectId,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "30") int size,
                                         @AuthenticationPrincipal UserPrincipal principal) {
        return updateService.search(q, userId, projectId, from, to, page, size, principal);
    }

    @DeleteMapping("/updates/{id}")
    @Operation(summary = "Delete an update", description = "Super Admins only.")
    public ResponseEntity<Void> deleteUpdate(@PathVariable UUID id, @AuthenticationPrincipal UserPrincipal principal) {
        updateService.delete(id, principal);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ tasks

    @GetMapping("/tasks")
    @Operation(summary = "Search tasks", description = "due: overdue, today, week, none. sort: due (default), updated, created. size up to 500.")
    public Page<WorkTaskResponse> tasks(@RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "false") boolean mine,
                                        @RequestParam(required = false) UUID assigneeId,
                                        @RequestParam(required = false) UUID reviewerId,
                                        @RequestParam(required = false) UUID projectId,
                                        @RequestParam(required = false) List<WorkTaskStatus> status,
                                        @RequestParam(required = false) String due,
                                        @RequestParam(required = false) Boolean urgent,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "50") int size,
                                        @RequestParam(required = false) String sort,
                                        @AuthenticationPrincipal UserPrincipal principal) {
        return taskService.search(q, mine, assigneeId, reviewerId, projectId, status, due, urgent, page, size, sort, principal);
    }

    @GetMapping("/tasks/count")
    @Operation(summary = "My task counts", description = "Overdue, due today and open: the menu badge.")
    public TaskCountResponse taskCount(@AuthenticationPrincipal UserPrincipal principal) {
        return taskService.count(principal);
    }

    @GetMapping("/tasks/{id}")
    @Operation(summary = "A task, with the update lines it appeared in")
    public WorkTaskDetailResponse task(@PathVariable UUID id, @AuthenticationPrincipal UserPrincipal principal) {
        return taskService.get(id, principal);
    }

    @PostMapping("/tasks")
    @Operation(summary = "Create a task", description = "Anyone can create a task and assign it to anyone.")
    public ResponseEntity<WorkTaskResponse> createTask(@RequestBody WorkTaskRequest request,
                                                       @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.create(request, principal));
    }

    @PutMapping("/tasks/{id}")
    @Operation(summary = "Change a task", description = "All fields. The creator, assignee, reviewer, Admins and Super Admins.")
    public WorkTaskResponse updateTask(@PathVariable UUID id, @RequestBody WorkTaskRequest request,
                                       @AuthenticationPrincipal UserPrincipal principal) {
        return taskService.update(id, request, principal);
    }

    @PatchMapping("/tasks/{id}/status")
    @Operation(summary = "Move a task to another status", description = "The board's drag and drop.")
    public WorkTaskResponse setTaskStatus(@PathVariable UUID id, @RequestBody WorkTaskStatusRequest request,
                                          @AuthenticationPrincipal UserPrincipal principal) {
        return taskService.setStatus(id, request == null ? null : request.status(), principal);
    }

    @DeleteMapping("/tasks/{id}")
    @Operation(summary = "Delete a task", description = "The creator, Admins and Super Admins. Update lines keep their text.")
    public ResponseEntity<Void> deleteTask(@PathVariable UUID id, @AuthenticationPrincipal UserPrincipal principal) {
        taskService.delete(id, principal);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ projects

    @GetMapping("/projects")
    @Operation(summary = "Projects", description = "Active first, with task counts and last activity.")
    public List<WorkProjectResponse> projects(@AuthenticationPrincipal UserPrincipal principal) {
        return projectService.list(principal);
    }

    @GetMapping("/projects/{id}")
    @Operation(summary = "A project")
    public WorkProjectResponse project(@PathVariable UUID id, @AuthenticationPrincipal UserPrincipal principal) {
        return projectService.get(id, principal);
    }

    @PostMapping("/projects")
    @Operation(summary = "Create a project", description = "Admins and Super Admins.")
    public ResponseEntity<WorkProjectResponse> createProject(@RequestBody WorkProjectRequest request,
                                                             @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(projectService.create(request, principal));
    }

    @PutMapping("/projects/{id}")
    @Operation(summary = "Change a project", description = "Admins and Super Admins.")
    public WorkProjectResponse updateProject(@PathVariable UUID id, @RequestBody WorkProjectRequest request,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        return projectService.update(id, request, principal);
    }

    @GetMapping("/projects/{id}/timeline")
    @Operation(summary = "A project's update lines", description = "Newest first.")
    public Page<UpdateLineResult> timeline(@PathVariable UUID id,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "30") int size,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        projectService.get(id, principal);   // 404 for an unknown project
        return updateService.search(null, null, id, null, null, page, size, principal);
    }

    @GetMapping("/people")
    @Operation(summary = "Active users", description = "For the assignee, reviewer and person pickers.")
    public List<PersonRef> people() {
        return updateService.people();
    }

    // ------------------------------------------------------------------ daily call order and import (Super Admins)

    @GetMapping("/call-members")
    @Operation(summary = "Daily call order", description = "Super Admins.")
    public List<CallMemberResponse> callMembers(@AuthenticationPrincipal UserPrincipal principal) {
        return updateService.callMembers(principal);
    }

    @PutMapping("/call-members")
    @Operation(summary = "Save the daily call order", description = "Super Admins. The list in call order, each in or out of the call.")
    public List<CallMemberResponse> saveCallMembers(@RequestBody List<CallMemberInput> members,
                                                    @AuthenticationPrincipal UserPrincipal principal) {
        return updateService.saveCallMembers(members, principal);
    }

    @PostMapping(value = "/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Preview a tracker import", description = "Super Admins. The names found, with a suggested user for each.")
    public ImportPreviewResponse importPreview(@RequestParam("file") MultipartFile file,
                                               @AuthenticationPrincipal UserPrincipal principal) throws IOException {
        return importService.preview(file.getBytes(), principal);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import the tracker", description = "Super Admins. mapping: JSON object of name → user id. Days someone already has an update are skipped.")
    public ImportResultResponse importRun(@RequestParam("file") MultipartFile file,
                                          @RequestParam("mapping") String mapping,
                                          @AuthenticationPrincipal UserPrincipal principal) throws IOException {
        Map<String, UUID> parsed;
        try {
            parsed = objectMapper.readValue(mapping, new TypeReference<Map<String, UUID>>() { });
        } catch (IOException e) {
            throw new FieldValidationException("mapping", "The name matching couldn't be read.");
        }
        return importService.run(file.getBytes(), parsed, principal);
    }
}
