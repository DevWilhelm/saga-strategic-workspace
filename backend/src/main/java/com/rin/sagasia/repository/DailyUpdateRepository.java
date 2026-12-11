package com.rin.sagasia.repository;

import com.rin.sagasia.entity.DailyUpdate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailyUpdateRepository extends JpaRepository<DailyUpdate, UUID> {

    Optional<DailyUpdate> findByUserIdAndWorkDate(UUID userId, LocalDate workDate);

    /** The person's latest update before a date: "yesterday's plan" on My Day (W5). */
    Optional<DailyUpdate> findFirstByUserIdAndWorkDateLessThanOrderByWorkDateDesc(UUID userId, LocalDate before);

    @Query("SELECT DISTINCT u FROM DailyUpdate u JOIN FETCH u.user LEFT JOIN FETCH u.items i "
            + "LEFT JOIN FETCH i.project LEFT JOIN FETCH i.task WHERE u.workDate BETWEEN :from AND :to")
    List<DailyUpdate> findBetweenWithItems(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("SELECT u.user.id, u.workDate FROM DailyUpdate u WHERE u.user.id IN :userIds AND u.workDate BETWEEN :from AND :to")
    List<Object[]> findKeysBetween(@Param("userIds") Collection<UUID> userIds,
                                   @Param("from") LocalDate from, @Param("to") LocalDate to);
}
