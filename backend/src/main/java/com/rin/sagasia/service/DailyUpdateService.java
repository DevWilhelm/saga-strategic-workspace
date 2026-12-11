package com.rin.sagasia.service;

import com.rin.sagasia.dto.work.*;
import com.rin.sagasia.security.UserPrincipal;
import org.springframework.data.domain.Page;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Daily updates, the Daily Call, the week grid and the call order (SPEC.md, 12.2 W3–W12, W15, W18). */
public interface DailyUpdateService {

    MyDayResponse myDay(LocalDate date, UserPrincipal actor);

    MyDayResponse saveMine(LocalDate date, DailyUpdateRequest request, UserPrincipal actor);

    DailyCallResponse day(LocalDate date, UserPrincipal actor);

    GridResponse grid(LocalDate from, LocalDate to, UserPrincipal actor);

    byte[] exportGrid(LocalDate from, LocalDate to, UserPrincipal actor);

    Page<UpdateLineResult> search(String q, UUID userId, UUID projectId, LocalDate from, LocalDate to,
                                  int page, int size, UserPrincipal actor);

    void delete(UUID id, UserPrincipal actor);

    /** Active users, for the task and search pickers (leave-only users can't use /api/users). */
    List<PersonRef> people();

    List<CallMemberResponse> callMembers(UserPrincipal actor);

    List<CallMemberResponse> saveCallMembers(List<CallMemberInput> members, UserPrincipal actor);
}
