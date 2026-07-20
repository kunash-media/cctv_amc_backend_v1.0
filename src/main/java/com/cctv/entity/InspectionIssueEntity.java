package com.cctv.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "inspection_issues")
public class InspectionIssueEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private CompanyEntity company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", nullable = false)
    private DepartmentEntity department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "camera_id")
    private CameraDetailEntity camera; // nullable - issue may not be camera-specific

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reported_by", nullable = false)
    private StaffEntity reportedBy;

    @Column(name = "issue_type", length = 30)
    private String issueType; // Hardware / Software / Network / Other

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "priority", length = 20)
    private String priority; // Low / Medium / High / Critical

    @Column(name = "status", length = 20)
    private String status = "Open"; // Open / In Progress / Resolved / Closed

    @Column(name = "resolution_remark", columnDefinition = "TEXT")
    private String resolutionRemark;

    @Column(name = "resolved_by", length = 150)
    private String resolvedBy;

    @Column(name = "resolved_date")
    private LocalDate resolvedDate;

    @Column(name = "approved")
    private Boolean approved = false;

    @Column(name = "approved_by", length = 150)
    private String approvedBy;

    @Column(name = "approved_date")
    private LocalDate approvedDate;

    @Column(name = "created_date", updatable = false)
    private LocalDate createdDate;

    // ── ADD after createdDate field, alongside the other columns ──
    @Column(name = "signature", columnDefinition = "LONGBLOB")
    private String signature; // base64 PNG

    // ── ADD after existing fields, before the no-arg constructor ──
    @OneToMany(mappedBy = "issue", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @com.fasterxml.jackson.annotation.JsonManagedReference(value = "issue-images")
    private List<InspectionIssueImageEntity> images = new ArrayList<>();

    public void addImage(InspectionIssueImageEntity image) {
        images.add(image);
        image.setIssue(this);
    }

    public InspectionIssueEntity() {}

    @PrePersist
    protected void onCreate() {
        this.createdDate = LocalDate.now();
    }

    // ── ADD getter/setter (near getImages()/setImages()) ──
    public String getSignature() { return signature; }
    public void setSignature(String signature) { this.signature = signature; }

    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public List<InspectionIssueImageEntity> getImages() { return images; }
    public void setImages(List<InspectionIssueImageEntity> images) { this.images = images; }

    public CompanyEntity getCompany() { return company; }
    public void setCompany(CompanyEntity company) { this.company = company; }

    public DepartmentEntity getDepartment() { return department; }
    public void setDepartment(DepartmentEntity department) { this.department = department; }

    public CameraDetailEntity getCamera() { return camera; }
    public void setCamera(CameraDetailEntity camera) { this.camera = camera; }

    public StaffEntity getReportedBy() { return reportedBy; }
    public void setReportedBy(StaffEntity reportedBy) { this.reportedBy = reportedBy; }

    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getResolutionRemark() { return resolutionRemark; }
    public void setResolutionRemark(String resolutionRemark) { this.resolutionRemark = resolutionRemark; }

    public String getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(String resolvedBy) { this.resolvedBy = resolvedBy; }

    public LocalDate getResolvedDate() { return resolvedDate; }
    public void setResolvedDate(LocalDate resolvedDate) { this.resolvedDate = resolvedDate; }

    public Boolean getApproved() { return approved; }
    public void setApproved(Boolean approved) { this.approved = approved; }

    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }

    public LocalDate getApprovedDate() { return approvedDate; }
    public void setApprovedDate(LocalDate approvedDate) { this.approvedDate = approvedDate; }

    public LocalDate getCreatedDate() { return createdDate; }
    public void setCreatedDate(LocalDate createdDate) { this.createdDate = createdDate; }
}