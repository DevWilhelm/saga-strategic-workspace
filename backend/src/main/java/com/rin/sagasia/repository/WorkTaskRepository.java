package com.rin.sagasia.repository;

import com.rin.sagasia.entity.WorkTask;
import com.rin.sagasia.enums.WorkTaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface WorkTaskRepository extends JpaRepository<WorkTask, UUID>, JpaSpecificationExecutor<WorkTask> {

    /** Open tasks of one person due on or before the date: the menu badge (W16). */
    @Query("SELECT count(t) FROM WorkTask t WHERE t.assignee.id = :userId AND t.status <> :done "
            + "AND t.dueDate IS NOT NULL AND t.dueDate < :date")
    long countOverdue(@Param("userId") UUID userId, @Param("date") LocalDate date, @Param("done") WorkTaskStatus done);

    @Query("SELECT count(t) FROM WorkTask t WHERE t.assignee.id = :userId AND t.status <> :done AND t.dueDate = :date")
    long countDueOn(@Param("userId") UUID userId, @Param("date") LocalDate date, @Param("done") WorkTaskStatus done);

    @Query("SELECT count(t) FROM WorkTask t WHERE t.assignee.id = :userId AND t.status <> :done")
    long countOpen(@Param("userId") UUID userId, @Param("done") WorkTaskStatus done);

    /** Per project and status: [projectId, status, count]. */
    @Query("SELECT t.project.id, t.status, count(t) FROM WorkTask t WHERE t.project IS NOT NULL GROUP BY t.project.id, t.status")
    List<Object[]> countByProjectAndStatus();

    /** Per project: [projectId, count] of open tasks past their due date. */
    @Query("SELECT t.project.id, count(t) FROM WorkTask t WHERE t.project IS NOT NULL AND t.status <> :done "
            + "AND t.dueDate IS NOT NULL AND t.dueDate < :date GROUP BY t.project.id")
    List<Object[]> countOverdueByProject(@Param("date") LocalDate date, @Param("done") WorkTaskStatus done);

    /** Per project: [projectId, last change]. */
    @Query("SELECT t.project.id, max(t.updatedAt) FROM WorkTask t WHERE t.project IS NOT NULL GROUP BY t.project.id")
    List<Object[]> lastChangeByProject();
}
