package com.rin.sagasia.repository;

import com.rin.sagasia.entity.WorkCallMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface WorkCallMemberRepository extends JpaRepository<WorkCallMember, UUID> {
}
