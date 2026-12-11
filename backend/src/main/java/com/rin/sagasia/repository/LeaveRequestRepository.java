package com.rin.sagasia.repository;

import com.rin.sagasia.entity.LeaveRequest;
import com.rin.sagasia.enums.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, UUID> {

    /** A person's requests that touch the given date range, in the given statuses. */
    @Query("SELECT r FROM LeaveRequest r WHERE r.user.id = :userId AND r.status IN :statuses "
            + "AND r.startDate <= :to AND r.endDate >= :from ORDER BY r.startDate")
    List<LeaveRequest> findOverlapping(@Param("userId") UUID userId,
                                       @Param("statuses") Collection<LeaveStatus> statuses,
                                       @Param("from") LocalDate from,
                                       @Param("to") LocalDate to);

    /** Requests of the given people (null = everyone) that touch the date range, with user and approver loaded. */
    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.user u LEFT JOIN FETCH r.approver "
            + "WHERE (:allUsers = true OR u.id IN :userIds) AND r.startDate <= :to AND r.endDate >= :from "
            + "ORDER BY r.startDate DESC, r.createdAt DESC")
    List<LeaveRequest> findForUsersBetween(@Param("allUsers") boolean allUsers,
                                           @Param("userIds") Collection<UUID> userIds,
                                           @Param("from") LocalDate from,
                                           @Param("to") LocalDate to);

    @Query("SELECT r FROM LeaveRequest r JOIN FETCH r.user LEFT JOIN FETCH r.approver WHERE r.status = :status ORDER BY r.createdAt")
    List<LeaveRequest> findByStatusWithUsers(@Param("status") LeaveStatus status);
}
