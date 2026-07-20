package com.cctv.service.serviceImpl;

import com.cctv.dto.request.CameraChecklistItemDto;
import com.cctv.dto.request.InspectionFormRequest;
import com.cctv.dto.request.InspectionReportUpdateRequest;
import com.cctv.dto.request.IssueRequest;
import com.cctv.dto.response.*;
import com.cctv.entity.*;
import com.cctv.repository.*;
import com.cctv.service.InspectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import java.util.stream.Collectors;

@Service
public class InspectionServiceImpl implements InspectionService {

    private static final Logger logger = LoggerFactory.getLogger(InspectionServiceImpl.class);

    private final CompanyRepository companyRepository;
    private final DepartmentRepository departmentRepository;
    private final CameraDetailRepository cameraDetailRepository;
    private final InspectionRepository inspectionRepository;
    private final InspectionCameraRepository inspectionCameraRepository;
    private final InspectionIssueRepository inspectionIssueRepository;
    private final StaffRepository staffRepository;
    private final InspectionImageRepository inspectionImageRepository;
    // ── ADD field ──
    private final InspectionIssueImageRepository inspectionIssueImageRepository;

    public InspectionServiceImpl(CompanyRepository companyRepository,
                                 DepartmentRepository departmentRepository,
                                 CameraDetailRepository cameraDetailRepository,
                                 InspectionRepository inspectionRepository,
                                 InspectionCameraRepository inspectionCameraRepository,
                                 InspectionIssueRepository inspectionIssueRepository,
                                 StaffRepository staffRepository,
                                 InspectionImageRepository inspectionImageRepository, InspectionIssueImageRepository inspectionIssueImageRepository) {
        this.companyRepository = companyRepository;
        this.departmentRepository = departmentRepository;
        this.cameraDetailRepository = cameraDetailRepository;
        this.inspectionRepository = inspectionRepository;
        this.inspectionCameraRepository = inspectionCameraRepository;
        this.inspectionIssueRepository = inspectionIssueRepository;
        this.staffRepository = staffRepository;
        this.inspectionImageRepository = inspectionImageRepository;
        this.inspectionIssueImageRepository = inspectionIssueImageRepository;
    }

    @Override
    public List<CompanyListResponse> getAllCompaniesWithDepartments() {
        logger.info("Fetching all companies with departments");
        List<CompanyEntity> companies = companyRepository.findAll();

        List<CompanyListResponse> result = companies.stream().map(company -> {
            CompanyListResponse dto = new CompanyListResponse();
            dto.setClientId(company.getCompanyId());
            dto.setClientName(company.getCompanyName());

            List<DepartmentEntity> depts = departmentRepository.findByCompany_CompanyId(company.getCompanyId());
            List<DepartmentSummaryDto> deptDtos = depts.stream().map(dep -> {
                DepartmentSummaryDto d = new DepartmentSummaryDto();
                d.setDepId(dep.getId());
                d.setDepName(dep.getDeptName());
                d.setPicId(dep.getPicId());
                long camCount = cameraDetailRepository.countByDepartment_IdAndStatus(dep.getId(), "ACTIVE");
                d.setTotalCamera(camCount);
                return d;
            }).collect(Collectors.toList());

            dto.setClientDepartments(deptDtos);
            return dto;
        }).collect(Collectors.toList());

        logger.info("Fetched {} companies", result.size());
        return result;
    }

    @Override
    public List<CameraResponseDto> getCamerasByDepartment(Long departmentId) {
        logger.info("Fetching cameras for departmentId={}", departmentId);

        if (departmentId == null) {
            logger.warn("departmentId is null - returning empty camera list");
            return new ArrayList<>();
        }

        departmentRepository.findById(departmentId)
                .orElseThrow(() -> {
                    logger.error("Department not found for id={}", departmentId);
                    return new NoSuchElementException("Department not found: " + departmentId);
                });

        List<CameraDetailEntity> cameras = cameraDetailRepository.findByDepartment_IdAndStatus(departmentId, "ACTIVE");

        if (cameras.isEmpty()) {
            // Edge case: department legitimately has zero cameras mapped yet — not an error
            logger.warn("No active cameras found for departmentId={}", departmentId);
        }

        List<CameraResponseDto> result = cameras.stream().map(cam -> {
            CameraResponseDto dto = new CameraResponseDto();
            dto.setCamId(cam.getId());
            dto.setCameraName(cam.getCameraName());
            dto.setCameraAngle(cam.getCameraAngle());
            dto.setCameraType(cam.getCameraType());
            return dto;
        }).collect(Collectors.toList());

        logger.info("Returning {} cameras for departmentId={}", result.size(), departmentId);
        return result;
    }

    @Override
    public LastVisitResponse getLastVisit(Long departmentId) {
        logger.info("Checking last visit for departmentId={}", departmentId);
        LastVisitResponse response = new LastVisitResponse();

        if (departmentId == null) {
            logger.warn("departmentId is null - cannot check last visit");
            response.setHasPreviousVisit(false);
            return response;
        }

        var lastInspectionOpt = inspectionRepository
                .findFirstByDepartment_IdOrderByVisitDateDescCreatedAtDesc(departmentId);

        if (lastInspectionOpt.isEmpty()) {
            logger.info("No previous inspection found for departmentId={}", departmentId);
            response.setHasPreviousVisit(false);
            return response;
        }

        InspectionEntity last = lastInspectionOpt.get();
        response.setHasPreviousVisit(true);
        response.setDate(last.getVisitDate().toString());
        response.setTime(last.getCreatedAt() != null
                ? last.getCreatedAt().format(DateTimeFormatter.ofPattern("hh:mm a"))
                : "");

        boolean sameDay = last.getVisitDate().isEqual(LocalDate.now());
        response.setSameDayConflict(sameDay);

        if (sameDay) {
            logger.warn("Same-day visit conflict detected for departmentId={} on date={}", departmentId, LocalDate.now());
        }

        return response;
    }

    @Override
    @Transactional
    public InspectionFormResponse submitInspection(InspectionFormRequest request, List<MultipartFile> images) {
        logger.info("Submitting inspection for companyId={}, departmentId={}, type={}, imageCount={}",
                request.getCompanyId(), request.getDepartmentId(), request.getInspectionType(),
                images != null ? images.size() : 0);

        if (request.getCompanyId() == null || request.getDepartmentId() == null) {
            logger.error("Missing companyId or departmentId in submit request");
            throw new IllegalArgumentException("Company and Department are required");
        }

        CompanyEntity company = companyRepository.findById(request.getCompanyId())
                .orElseThrow(() -> {
                    logger.error("Company not found id={}", request.getCompanyId());
                    return new NoSuchElementException("Company not found: " + request.getCompanyId());
                });

        DepartmentEntity department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> {
                    logger.error("Department not found id={}", request.getDepartmentId());
                    return new NoSuchElementException("Department not found: " + request.getDepartmentId());
                });

        if (request.getEngineerEmpPrimeId() == null) {
            logger.error("Missing engineer id in submit request");
            throw new IllegalArgumentException("Engineer (checked-by) is required");
        }

        StaffEntity engineer = staffRepository.findById(request.getEngineerEmpPrimeId())
                .orElseThrow(() -> {
                    logger.error("Engineer/staff not found id={}", request.getEngineerEmpPrimeId());
                    return new NoSuchElementException("Engineer not found: " + request.getEngineerEmpPrimeId());
                });

        boolean isMonthly = "monthly".equalsIgnoreCase(request.getInspectionType());

        if (isMonthly) {
            if (!StringUtils.hasText(request.getSignature())) {
                logger.error("Signature missing for monthly inspection submit, departmentId={}", request.getDepartmentId());
                throw new IllegalArgumentException("Signature is required for monthly inspection submission");
            }
            if (request.getCameraDetails() == null || request.getCameraDetails().isEmpty()) {
                long camCount = cameraDetailRepository.countByDepartment_IdAndStatus(department.getId(), "ACTIVE");
                if (camCount > 0) {
                    throw new IllegalArgumentException("Camera checklist is required — " + camCount + " active cameras expected");
                }
            } else {
                long unchecked = request.getCameraDetails().stream()
                        .filter(c -> c.getWorking() == null)
                        .count();
                if (unchecked > 0) {
                    logger.error("{} cameras left unchecked for departmentId={}", unchecked, department.getId());
                    throw new IllegalArgumentException(unchecked + " camera(s) not checked yet");
                }
            }
        }

        LocalDate visitDate;
        try {
            visitDate = StringUtils.hasText(request.getVisitDate())
                    ? LocalDate.parse(request.getVisitDate())
                    : LocalDate.now();
        } catch (Exception e) {
            logger.error("Invalid visitDate format: {}", request.getVisitDate(), e);
            throw new IllegalArgumentException("Invalid visit date format, expected yyyy-MM-dd");
        }

        InspectionEntity inspection = new InspectionEntity();
        inspection.setCompany(company);
        inspection.setDepartment(department);
        inspection.setEngineer(engineer);
        inspection.setInspectionType(request.getInspectionType());
        inspection.setVendorName(request.getVendorName());
        inspection.setContactPerson(request.getContactPerson());
        inspection.setVisitDate(visitDate);
        inspection.setRemarks(request.getRemarks());
        inspection.setSignature(request.getSignature());

        List<CameraChecklistItemDto> checklist = request.getCameraDetails() != null
                ? request.getCameraDetails()
                : new ArrayList<>();

        int workingCount = 0;
        int faultyCount = 0;
        List<InspectionCameraEntity> cameraEntities = new ArrayList<>();

        int srNo = 1;
        for (CameraChecklistItemDto item : checklist) {
            if (item.getCamId() == null) {
                logger.warn("Skipping checklist item with null camId during submit, departmentId={}", department.getId());
                continue;
            }
            CameraDetailEntity camera = cameraDetailRepository.findById(item.getCamId())
                    .orElseThrow(() -> {
                        logger.error("Camera not found id={} during inspection submit", item.getCamId());
                        return new NoSuchElementException("Camera not found: " + item.getCamId());
                    });

            boolean working = Boolean.TRUE.equals(item.getWorking());
            if (working) workingCount++; else faultyCount++;

            InspectionCameraEntity ice = new InspectionCameraEntity();
            ice.setInspection(inspection);
            ice.setCamera(camera);
            ice.setSrNo(srNo++);
            ice.setWorking(working);
            ice.setLensCleaning(StringUtils.hasText(item.getLensCleaning())
                    ? item.getLensCleaning() : (working ? "Done" : "Pending"));
            ice.setVisualOnTv(StringUtils.hasText(item.getVisualOnTv())
                    ? item.getVisualOnTv() : (working ? "Yes" : "No"));
            ice.setFocusAngle(StringUtils.hasText(item.getFocusAngle())
                    ? item.getFocusAngle() : (working ? "Correct" : "Adjustment Required"));
            ice.setDamage(item.getDamage());
            ice.setAbnormality(item.getAbnormality());

            cameraEntities.add(ice);
        }

        inspection.setTotalCameras(cameraEntities.size());
        inspection.setWorkingCount(workingCount);
        inspection.setFaultyCount(faultyCount);
        inspection.setCameraChecklist(cameraEntities);

        // ── Handle images: read bytes, store as BLOB rows linked to this inspection ──
        if (images != null) {
            for (MultipartFile file : images) {
                if (file == null || file.isEmpty()) {
                    logger.warn("Skipping empty image file during submit, departmentId={}", department.getId());
                    continue;
                }
                if (!StringUtils.hasText(file.getContentType()) || !file.getContentType().startsWith("image/")) {
                    logger.warn("Skipping non-image file '{}' (contentType={})", file.getOriginalFilename(), file.getContentType());
                    continue;
                }
                try {
                    InspectionImageEntity imgEntity = new InspectionImageEntity();
                    imgEntity.setFileName(StringUtils.cleanPath(
                            file.getOriginalFilename() != null ? file.getOriginalFilename() : "image"));
                    imgEntity.setContentType(file.getContentType());
                    imgEntity.setImageData(file.getBytes());
                    imgEntity.setFileSize(file.getSize());
                    inspection.addImage(imgEntity);
                } catch (IOException e) {
                    logger.error("Failed to read bytes for uploaded image '{}'", file.getOriginalFilename(), e);
                    throw new RuntimeException("Failed to process uploaded image: " + file.getOriginalFilename(), e);
                }
            }
        }

        InspectionEntity saved = inspectionRepository.save(inspection);
        logger.info("Inspection saved successfully id={}, total={}, working={}, faulty={}, images={}",
                saved.getId(), saved.getTotalCameras(), saved.getWorkingCount(), saved.getFaultyCount(),
                saved.getImages().size());

        InspectionFormResponse response = new InspectionFormResponse();
        response.setInspectionId(saved.getId());
        response.setMessage("Inspection submitted successfully");
        response.setTotalCameras(saved.getTotalCameras());
        response.setWorkingCount(saved.getWorkingCount());
        response.setFaultyCount(saved.getFaultyCount());
        response.setImageUrls(saved.getImages().stream()
                .map(img -> "/api/inspection/image/" + img.getId())
                .collect(Collectors.toList()));
        return response;
    }

    @Override
    public InspectionImageEntity getImage(Long imageId) {
        logger.info("Fetching image id={}", imageId);
        return inspectionImageRepository.findById(imageId)
                .orElseThrow(() -> {
                    logger.error("Image not found id={}", imageId);
                    return new NoSuchElementException("Image not found: " + imageId);
                });
    }
    @Override
    public InspectionIssueImageEntity getIssueImage(Long imageId) {
        logger.info("Fetching issue image id={}", imageId);
        return inspectionIssueImageRepository.findById(imageId)
                .orElseThrow(() -> {
                    logger.error("Issue image not found id={}", imageId);
                    return new NoSuchElementException("Issue image not found: " + imageId);
                });
    }




    // @Override createIssue(IssueRequest request) method entirely with:
    @Override
    @Transactional
    public IssueResponse createIssue(IssueRequest request, MultipartFile signature, List<MultipartFile> images) {
        logger.info("Creating issue for companyId={}, departmentId={}, cameraId={}, hasSignature={}, imageCount={}",
                request.getCompanyId(), request.getDepartmentId(), request.getCameraId(),
                signature != null && !signature.isEmpty(), images != null ? images.size() : 0);

        if (request.getCompanyId() == null || request.getDepartmentId() == null) {
            logger.error("Missing companyId/departmentId for issue creation");
            throw new IllegalArgumentException("Company and Department are required");
        }
        if (request.getReportedByEmpPrimeId() == null) {
            logger.error("Missing reportedBy for issue creation");
            throw new IllegalArgumentException("Reported-by engineer is required");
        }
        if (signature == null || signature.isEmpty()) {
            logger.error("Missing signature for issue creation, departmentId={}", request.getDepartmentId());
            throw new IllegalArgumentException("Signature is required for issue submission");
        }

        CompanyEntity company = companyRepository.findById(request.getCompanyId())
                .orElseThrow(() -> new NoSuchElementException("Company not found: " + request.getCompanyId()));
        DepartmentEntity department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new NoSuchElementException("Department not found: " + request.getDepartmentId()));
        StaffEntity reporter = staffRepository.findById(request.getReportedByEmpPrimeId())
                .orElseThrow(() -> new NoSuchElementException("Staff not found: " + request.getReportedByEmpPrimeId()));

        CameraDetailEntity camera = null;
        if (request.getCameraId() != null) {
            camera = cameraDetailRepository.findById(request.getCameraId())
                    .orElseThrow(() -> {
                        logger.error("Camera not found id={} for issue creation", request.getCameraId());
                        return new NoSuchElementException("Camera not found: " + request.getCameraId());
                    });
        } else {
            logger.info("Issue created without a specific camera reference (general issue)");
        }

        InspectionIssueEntity issue = new InspectionIssueEntity();
        issue.setCompany(company);
        issue.setDepartment(department);
        issue.setCamera(camera);
        issue.setReportedBy(reporter);
        issue.setIssueType(request.getIssueType());
        issue.setDescription(request.getDescription());
        issue.setPriority(request.getPriority());
        issue.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "Open");
        issue.setResolutionRemark(request.getResolutionRemark());

        // ── Convert signature file to base64 and store, same shape as InspectionEntity.signature ──
        try {
            String base64Signature = "data:" + signature.getContentType() + ";base64,"
                    + java.util.Base64.getEncoder().encodeToString(signature.getBytes());
            issue.setSignature(base64Signature);
        } catch (IOException e) {
            logger.error("Failed to read signature bytes for issue creation, departmentId={}", request.getDepartmentId(), e);
            throw new RuntimeException("Failed to process signature image", e);
        }

        if ("Resolved".equalsIgnoreCase(issue.getStatus())) {
            issue.setResolvedBy(reporter.getFirstName() + " " + reporter.getLastName());
            issue.setResolvedDate(LocalDate.now());
            logger.info("Issue created directly in Resolved state by staffId={}", reporter.getEmployeePrimeId());
        }

        // ── Handle site photos: read bytes, store as BLOB rows linked to this issue ──
        if (images != null) {
            for (MultipartFile file : images) {
                if (file == null || file.isEmpty()) {
                    logger.warn("Skipping empty image file during issue creation, departmentId={}", department.getId());
                    continue;
                }
                if (!StringUtils.hasText(file.getContentType()) || !file.getContentType().startsWith("image/")) {
                    logger.warn("Skipping non-image file '{}' (contentType={})", file.getOriginalFilename(), file.getContentType());
                    continue;
                }
                try {
                    InspectionIssueImageEntity imgEntity = new InspectionIssueImageEntity();
                    imgEntity.setFileName(StringUtils.cleanPath(
                            file.getOriginalFilename() != null ? file.getOriginalFilename() : "image"));
                    imgEntity.setContentType(file.getContentType());
                    imgEntity.setImageData(file.getBytes());
                    imgEntity.setFileSize(file.getSize());
                    issue.addImage(imgEntity);
                } catch (IOException e) {
                    logger.error("Failed to read bytes for uploaded issue image '{}'", file.getOriginalFilename(), e);
                    throw new RuntimeException("Failed to process uploaded image: " + file.getOriginalFilename(), e);
                }
            }
        }

        InspectionIssueEntity saved = inspectionIssueRepository.save(issue);
        logger.info("Issue saved id={}, images={}", saved.getId(), saved.getImages().size());

        return mapIssueToResponse(saved);
    }


    @Override
    public List<IssueResponse> getIssuesByDepartment(Long departmentId) {
        logger.info("Fetching issues for departmentId={}", departmentId);
        if (departmentId == null) {
            logger.warn("departmentId null - returning empty issue list");
            return new ArrayList<>();
        }
        List<InspectionIssueEntity> issues = inspectionIssueRepository.findByDepartment_IdOrderByCreatedDateDesc(departmentId);
        logger.info("Found {} issues for departmentId={}", issues.size(), departmentId);
        return issues.stream().map(this::mapIssueToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteIssue(Long issueId) {
        logger.info("Deleting issue id={}", issueId);
        if (!inspectionIssueRepository.existsById(issueId)) {
            logger.error("Issue not found for deletion id={}", issueId);
            throw new NoSuchElementException("Issue not found: " + issueId);
        }
        inspectionIssueRepository.deleteById(issueId);
        logger.info("Issue deleted id={}", issueId);
    }

    private IssueResponse mapIssueToResponse(InspectionIssueEntity issue) {
        IssueResponse dto = new IssueResponse();
        dto.setId(issue.getId());
        dto.setCompany(issue.getCompany() != null ? issue.getCompany().getCompanyName() : null);
        dto.setDepartment(issue.getDepartment() != null ? issue.getDepartment().getDeptName() : null);
        dto.setCamera(issue.getCamera() != null ? issue.getCamera().getCameraName() : null);
        dto.setIssueType(issue.getIssueType());
        dto.setDescription(issue.getDescription());
        dto.setPriority(issue.getPriority());
        dto.setStatus(issue.getStatus());
        dto.setResolutionRemark(issue.getResolutionRemark());
        dto.setResolvedBy(issue.getResolvedBy());
        dto.setResolvedDate(issue.getResolvedDate() != null ? issue.getResolvedDate().toString() : null);
        dto.setCreatedDate(issue.getCreatedDate() != null ? issue.getCreatedDate().toString() : null);
        dto.setImageUrls(issue.getImages().stream()
                .map(img -> "/api/inspection/issues/image/" + img.getId())
                .collect(Collectors.toList()));

        // REPLACE (if you added a raw setSignature line earlier) or ADD:
        dto.setSignature(StringUtils.hasText(issue.getSignature())
                ? "/api/inspection/issues/signature/" + issue.getId()
                : null);
        return dto;
    }

    @Override
    public List<InspectionReportResponse> getAllReports() {
        logger.info("Fetching all inspection reports");
        List<InspectionEntity> all = inspectionRepository.findAll();
        logger.info("Found {} inspection reports", all.size());
        return all.stream().map(this::mapToReportResponse).collect(Collectors.toList());
    }

    @Override
    public InspectionReportResponse getReportById(Long id) {
        logger.info("Fetching inspection report id={}", id);
        InspectionEntity entity = inspectionRepository.findById(id)
                .orElseThrow(() -> {
                    logger.error("Inspection report not found id={}", id);
                    return new NoSuchElementException("Inspection report not found: " + id);
                });
        return mapToReportResponse(entity);
    }

    @Override
    @Transactional
    public InspectionReportResponse updateReport(Long id, InspectionReportUpdateRequest request) {
        logger.info("Updating inspection report id={}", id);
        InspectionEntity entity = inspectionRepository.findById(id)
                .orElseThrow(() -> {
                    logger.error("Inspection report not found for update id={}", id);
                    return new NoSuchElementException("Inspection report not found: " + id);
                });

        if (StringUtils.hasText(request.getVisitDate())) {
            try {
                entity.setVisitDate(LocalDate.parse(request.getVisitDate()));
            } catch (Exception e) {
                logger.error("Invalid visitDate on report update id={}: {}", id, request.getVisitDate());
                throw new IllegalArgumentException("Invalid visit date format, expected yyyy-MM-dd");
            }
        }
        if (request.getTotal() != null) entity.setTotalCameras(request.getTotal());
        if (request.getWorking() != null) entity.setWorkingCount(request.getWorking());
        if (request.getFaulty() != null) entity.setFaultyCount(request.getFaulty());
        if (request.getRemarks() != null) entity.setRemarks(request.getRemarks());

        InspectionEntity saved = inspectionRepository.save(entity);
        logger.info("Inspection report updated id={}", saved.getId());
        return mapToReportResponse(saved);
    }

    @Override
    @Transactional
    public void deleteReport(Long id) {
        logger.info("Deleting inspection report id={}", id);
        if (!inspectionRepository.existsById(id)) {
            logger.error("Inspection report not found for deletion id={}", id);
            throw new NoSuchElementException("Inspection report not found: " + id);
        }
        inspectionRepository.deleteById(id);
        logger.info("Inspection report deleted id={}", id);
    }

    @Override
    @Transactional
    public InspectionReportResponse approveReport(Long id, String approvedBy) {
        logger.info("Approving inspection report id={} by '{}'", id, approvedBy);
        if (!StringUtils.hasText(approvedBy)) {
            logger.error("Missing approvedBy for report approval id={}", id);
            throw new IllegalArgumentException("approvedBy is required");
        }
        InspectionEntity entity = inspectionRepository.findById(id)
                .orElseThrow(() -> {
                    logger.error("Inspection report not found for approval id={}", id);
                    return new NoSuchElementException("Inspection report not found: " + id);
                });
        if (Boolean.TRUE.equals(entity.getApproved())) {
            logger.warn("Report id={} already approved, ignoring re-approval attempt", id);
            return mapToReportResponse(entity);
        }
        entity.setApproved(true);
        entity.setApprovedBy(approvedBy);
        entity.setApprovedDate(LocalDate.now());
        InspectionEntity saved = inspectionRepository.save(entity);
        logger.info("Inspection report approved id={}", saved.getId());
        return mapToReportResponse(saved);
    }

    @Override
    public List<IssueResponse> getAllIssues() {
        logger.info("Fetching all issues (all departments)");
        List<InspectionIssueEntity> all = inspectionIssueRepository.findAll();
        logger.info("Found {} issues", all.size());
        return all.stream().map(this::mapIssueToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public IssueResponse approveIssue(Long id, String approvedBy) {
        logger.info("Approving issue id={} by '{}'", id, approvedBy);
        if (!StringUtils.hasText(approvedBy)) {
            logger.error("Missing approvedBy for issue approval id={}", id);
            throw new IllegalArgumentException("approvedBy is required");
        }
        InspectionIssueEntity issue = inspectionIssueRepository.findById(id)
                .orElseThrow(() -> {
                    logger.error("Issue not found for approval id={}", id);
                    return new NoSuchElementException("Issue not found: " + id);
                });
        if (Boolean.TRUE.equals(issue.getApproved())) {
            logger.warn("Issue id={} already approved, ignoring re-approval attempt", id);
            return mapIssueToResponse(issue);
        }
        issue.setApproved(true);
        issue.setApprovedBy(approvedBy);
        issue.setApprovedDate(LocalDate.now());
        InspectionIssueEntity saved = inspectionIssueRepository.save(issue);
        logger.info("Issue approved id={}", saved.getId());
        return mapIssueToResponse(saved);
    }


    @Override
    public List<IssueResponse> getIssuesByCompany(Long companyId) {
        logger.info("Fetching issues for companyId={}", companyId);
        if (companyId == null) {
            logger.warn("companyId null - returning empty issue list");
            return new ArrayList<>();
        }
        List<InspectionIssueEntity> issues = inspectionIssueRepository.findByCompany_CompanyIdOrderByCreatedDateDesc(companyId);
        logger.info("Found {} issues for companyId={}", issues.size(), companyId);
        return issues.stream().map(this::mapIssueToResponse).collect(Collectors.toList());
    }

    @Override
    public String getIssueSignatureDataUri(Long issueId) {
        logger.info("Fetching signature for issueId={}", issueId);
        InspectionIssueEntity issue = inspectionIssueRepository.findById(issueId)
                .orElseThrow(() -> {
                    logger.error("Issue not found for signature fetch id={}", issueId);
                    return new NoSuchElementException("Issue not found: " + issueId);
                });
        return issue.getSignature();
    }

    // ADD, near getIssuesByCompany():
    @Override
    public IssueResponse getIssueById(Long id) {
        logger.info("Fetching issue id={}", id);
        InspectionIssueEntity issue = inspectionIssueRepository.findById(id)
                .orElseThrow(() -> {
                    logger.error("Issue not found id={}", id);
                    return new NoSuchElementException("Issue not found: " + id);
                });
        return mapIssueToResponse(issue);
    }

    // ── Helper: maps entity -> report response, including camera checklist + image URLs ──
    private InspectionReportResponse mapToReportResponse(InspectionEntity e) {
        InspectionReportResponse dto = new InspectionReportResponse();
        dto.setId(e.getId());
        dto.setCompany(e.getCompany() != null ? e.getCompany().getCompanyName() : null);
        dto.setDepartment(e.getDepartment() != null ? e.getDepartment().getDeptName() : null);
        dto.setEngineer(e.getEngineer() != null
                ? (e.getEngineer().getFirstName() + " " + e.getEngineer().getLastName()) : null);
        dto.setVendor(e.getVendorName());
        dto.setBsidPic(e.getContactPerson());
        dto.setDate(e.getVisitDate() != null ? e.getVisitDate().toString() : null);
        dto.setTotal(e.getTotalCameras());
        dto.setWorking(e.getWorkingCount());
        dto.setFaulty(e.getFaultyCount());
        dto.setRemarks(e.getRemarks());
        dto.setSignature(e.getSignature());
        dto.setApproved(e.getApproved());
        dto.setApprovedBy(e.getApprovedBy());
        dto.setApprovedDate(e.getApprovedDate() != null ? e.getApprovedDate().toString() : null);
        dto.setImageUrls(e.getImages().stream()
                .map(img -> "/api/inspection/image/" + img.getId())
                .collect(Collectors.toList()));
        dto.setCameraDetails(e.getCameraChecklist().stream().map(cc -> {
            CameraChecklistResponseDto c = new CameraChecklistResponseDto();
            c.setSrNo(cc.getSrNo());
            c.setCameraName(cc.getCamera() != null ? cc.getCamera().getCameraName() : null);
            c.setCameraType(cc.getCamera() != null ? cc.getCamera().getCameraType() : null);
            c.setWorking(Boolean.TRUE.equals(cc.getWorking()) ? "Yes" : "No");
            c.setLensCleaning(cc.getLensCleaning());
            c.setVisualOnTv(cc.getVisualOnTv());
            c.setFocusAngle(cc.getFocusAngle());
            c.setDamage(cc.getDamage());
            c.setAbnormality(cc.getAbnormality());
            return c;
        }).collect(Collectors.toList()));
        return dto;
    }
}