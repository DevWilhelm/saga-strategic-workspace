package com.rin.sagasia.repository;

import com.rin.sagasia.entity.AccountNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface AccountNoteRepository extends JpaRepository<AccountNote, UUID> {
    // Grouped counts for one page of accounts, instead of one count query per row.
    @Query("select n.account.id, count(n) from AccountNote n where n.account.id in :accountIds group by n.account.id")
    List<Object[]> countByAccountIds(@Param("accountIds") Collection<UUID> accountIds);

    List<AccountNote> findByAccountIdOrderByCreatedDateDesc(UUID accountId);
    long countByAccountId(UUID accountId);
}

