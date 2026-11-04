package com.rin.sagasia.repository;

import com.rin.sagasia.entity.AccountNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AccountNoteRepository extends JpaRepository<AccountNote, UUID> {
    List<AccountNote> findByAccountIdOrderByCreatedDateDesc(UUID accountId);
    long countByAccountId(UUID accountId);
}

