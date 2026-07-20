package com.cctv.repository;

import com.cctv.entity.InspectionIssueEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface InspectionIssueRepository extends JpaRepository<InspectionIssueEntity, Long> {
    List<InspectionIssueEntity> findByDepartment_IdOrderByCreatedDateDesc(Long departmentId);
    List<InspectionIssueEntity> findByCompany_CompanyIdOrderByCreatedDateDesc(Long companyId);


}