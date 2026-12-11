package com.rin.sagasia.repository;

import com.rin.sagasia.entity.LeaveSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LeaveSettingRepository extends JpaRepository<LeaveSetting, String> {
}
