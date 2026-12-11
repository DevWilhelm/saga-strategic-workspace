package com.rin.sagasia.repository;

import com.rin.sagasia.entity.LeaveApprover;
import com.rin.sagasia.enums.ApprovalStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LeaveApproverRepository extends JpaRepository<LeaveApprover, ApprovalStep> {
}
