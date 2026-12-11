package com.rin.sagasia.repository;

import com.rin.sagasia.entity.DailyUpdateItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface DailyUpdateItemRepository extends JpaRepository<DailyUpdateItem, UUID>, JpaSpecificationExecutor<DailyUpdateItem> {

    /** The update lines a task appeared in, newest first (task dialog). */
    @Query("SELECT i FROM DailyUpdateItem i JOIN FETCH i.update u JOIN FETCH u.user WHERE i.task.id = :taskId "
            + "ORDER BY u.workDate DESC, i.kind ASC, i.position ASC")
    List<DailyUpdateItem> findByTaskWithUpdate(@Param("taskId") UUID taskId);

    /** Before a task is deleted, its lines keep their text but lose the link. */
    @Modifying
    @Query("UPDATE DailyUpdateItem i SET i.task = null WHERE i.task.id = :taskId")
    int unlinkTask(@Param("taskId") UUID taskId);

    /** Per project: [projectId, latest work date]. */
    @Query("SELECT i.project.id, max(u.workDate) FROM DailyUpdateItem i JOIN i.update u WHERE i.project IS NOT NULL GROUP BY i.project.id")
    List<Object[]> lastLineByProject();

    @Query("SELECT max(u.workDate) FROM DailyUpdateItem i JOIN i.update u WHERE i.project.id = :projectId")
    LocalDate lastLineDate(@Param("projectId") UUID projectId);
}
