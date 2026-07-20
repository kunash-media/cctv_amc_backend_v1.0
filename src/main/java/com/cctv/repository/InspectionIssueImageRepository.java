package com.cctv.repository;

import com.cctv.entity.InspectionIssueImageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InspectionIssueImageRepository extends JpaRepository<InspectionIssueImageEntity, Long> {
}