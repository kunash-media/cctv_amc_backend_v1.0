package com.cctv.controller;

import com.cctv.dto.request.ApproveRequest;
import com.cctv.dto.request.InspectionFormRequest;
import com.cctv.dto.request.InspectionReportUpdateRequest;
import com.cctv.dto.request.IssueRequest;
import com.cctv.dto.response.*;
import com.cctv.service.InspectionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/api/inspection")
public class InspectionController {

    private static final Logger logger = LoggerFactory.getLogger(InspectionController.class);

    private final InspectionService inspectionService;
    private final ObjectMapper objectMapper;

    public InspectionController(InspectionService inspectionService, ObjectMapper objectMapper) {
        this.inspectionService = inspectionService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/companies")
    public ResponseEntity<List<CompanyListResponse>> getCompanies() {
        logger.info("GET /api/inspection/companies called");
        return ResponseEntity.ok(inspectionService.getAllCompaniesWithDepartments());
    }

    @GetMapping("/departments/{departmentId}/cameras")
    public ResponseEntity<List<CameraResponseDto>> getCamerasByDepartment(@PathVariable Long departmentId) {
        logger.info("GET /api/inspection/departments/{}/cameras called", departmentId);
        return ResponseEntity.ok(inspectionService.getCamerasByDepartment(departmentId));
    }

    @GetMapping("/departments/{departmentId}/last-visit")
    public ResponseEntity<LastVisitResponse> getLastVisit(@PathVariable Long departmentId) {
        logger.info("GET /api/inspection/departments/{}/last-visit called", departmentId);
        return ResponseEntity.ok(inspectionService.getLastVisit(departmentId));
    }

    /**
     * Single-shot submit: JSON payload ("data" part) + image files ("images" part)
     * in one multipart/form-data request. Images are stored as BLOB in DB.
     */
    @PostMapping(value = "/submit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<InspectionFormResponse> submitInspection(
            @RequestPart("data") String dataJson,
            @RequestPart(value = "images", required = false) List<MultipartFile> images) throws Exception {

        InspectionFormRequest request = objectMapper.readValue(dataJson, InspectionFormRequest.class);

        logger.info("POST /api/inspection/submit called for companyId={}, departmentId={}, imageCount={}",
                request.getCompanyId(), request.getDepartmentId(),
                images != null ? images.size() : 0);

        InspectionFormResponse response = inspectionService.submitInspection(
                request, images != null ? images : Collections.emptyList());

        logger.info("Inspection submitted successfully, inspectionId={}", response.getInspectionId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Serves a single inspection image as raw bytes, streamed from DB BLOB.
     * Used as the src for <img> tags — frontend never sees base64.
     */
    @GetMapping("/image/{imageId}")
    public ResponseEntity<byte[]> getImage(@PathVariable Long imageId) {
        logger.info("GET /api/inspection/image/{} called", imageId);
        var image = inspectionService.getImage(imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        image.getContentType() != null ? image.getContentType() : "application/octet-stream"))
                .body(image.getImageData());
    }

//    @PostMapping("/issues")
//    public ResponseEntity<IssueResponse> createIssue(@RequestBody IssueRequest request) {
//        logger.info("POST /api/inspection/issues called for departmentId={}", request.getDepartmentId());
//        IssueResponse response = inspectionService.createIssue(request);
//        logger.info("Issue created successfully id={}", response.getId());
//        return ResponseEntity.status(HttpStatus.CREATED).body(response);
//    }

    // WITH:
    // REPLACE the createIssue endpoint entirely with:
    @PostMapping(value = "/issues", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<IssueResponse> createIssue(
            @RequestPart("data") String dataJson,
            @RequestPart("signature") MultipartFile signature,
            @RequestPart(value = "images", required = false) List<MultipartFile> images) throws Exception {

        IssueRequest request = objectMapper.readValue(dataJson, IssueRequest.class);

        logger.info("POST /api/inspection/issues called for departmentId={}, hasSignature={}, imageCount={}",
                request.getDepartmentId(), signature != null && !signature.isEmpty(),
                images != null ? images.size() : 0);

        IssueResponse response = inspectionService.createIssue(
                request, signature, images != null ? images : Collections.emptyList());

        logger.info("Issue created successfully id={}", response.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/issues/image/{imageId}")
    public ResponseEntity<byte[]> getIssueImage(@PathVariable Long imageId) {
        logger.info("GET /api/inspection/issues/image/{} called", imageId);
        var image = inspectionService.getIssueImage(imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        image.getContentType() != null ? image.getContentType() : "application/octet-stream"))
                .body(image.getImageData());
    }

    @GetMapping("/issues")
    public ResponseEntity<List<IssueResponse>> getIssues(@RequestParam Long departmentId) {
        logger.info("GET /api/inspection/issues called for departmentId={}", departmentId);
        return ResponseEntity.ok(inspectionService.getIssuesByDepartment(departmentId));
    }

    @DeleteMapping("/issues/{issueId}")
    public ResponseEntity<Void> deleteIssue(@PathVariable Long issueId) {
        logger.info("DELETE /api/inspection/issues/{} called", issueId);
        inspectionService.deleteIssue(issueId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/reports")
    public ResponseEntity<List<InspectionReportResponse>> getAllReports() {
        logger.info("GET /api/inspection/reports called");
        return ResponseEntity.ok(inspectionService.getAllReports());
    }

    @GetMapping("/reports/{id}")
    public ResponseEntity<InspectionReportResponse> getReportById(@PathVariable Long id) {
        logger.info("GET /api/inspection/reports/{} called", id);
        return ResponseEntity.ok(inspectionService.getReportById(id));
    }

    @PutMapping("/reports/{id}")
    public ResponseEntity<InspectionReportResponse> updateReport(
            @PathVariable Long id, @RequestBody InspectionReportUpdateRequest request) {
        logger.info("PUT /api/inspection/reports/{} called", id);
        return ResponseEntity.ok(inspectionService.updateReport(id, request));
    }

    @DeleteMapping("/reports/{id}")
    public ResponseEntity<Void> deleteReport(@PathVariable Long id) {
        logger.info("DELETE /api/inspection/reports/{} called", id);
        inspectionService.deleteReport(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reports/{id}/approve")
    public ResponseEntity<InspectionReportResponse> approveReport(
            @PathVariable Long id, @RequestBody ApproveRequest request) {
        logger.info("POST /api/inspection/reports/{}/approve called", id);
        return ResponseEntity.ok(inspectionService.approveReport(id, request.getApprovedBy()));
    }

    @GetMapping("/issues/all")
    public ResponseEntity<List<IssueResponse>> getAllIssues() {
        logger.info("GET /api/inspection/issues/all called");
        return ResponseEntity.ok(inspectionService.getAllIssues());
    }

    @PostMapping("/issues/{id}/approve")
    public ResponseEntity<IssueResponse> approveIssue(
            @PathVariable Long id, @RequestBody ApproveRequest request) {
        logger.info("POST /api/inspection/issues/{}/approve called", id);
        return ResponseEntity.ok(inspectionService.approveIssue(id, request.getApprovedBy()));
    }

    // ADD, near the other issue endpoints:
    @GetMapping("/issue/company/{companyId}")
    public ResponseEntity<List<IssueResponse>> getIssuesByCompany(@PathVariable Long companyId) {
        logger.info("GET /api/inspection/issue/{} called", companyId);
        return ResponseEntity.ok(inspectionService.getIssuesByCompany(companyId));
    }

    @GetMapping("/issue/{id}")
    public ResponseEntity<IssueResponse> getIssueById(@PathVariable Long id) {
        logger.info("GET /api/inspection/issue/{} called", id);
        return ResponseEntity.ok(inspectionService.getIssueById(id));
    }

    @GetMapping("/issues/signature/{issueId}")
    public ResponseEntity<byte[]> getIssueSignature(@PathVariable Long issueId) {
        logger.info("GET /api/inspection/issues/signature/{} called", issueId);
        String dataUri = inspectionService.getIssueSignatureDataUri(issueId);
        if (dataUri == null || !dataUri.contains(",")) {
            return ResponseEntity.notFound().build();
        }
        String meta = dataUri.substring(0, dataUri.indexOf(","));       // "data:image/png;base64"
        String base64Data = dataUri.substring(dataUri.indexOf(",") + 1);
        String contentType = meta.substring(5, meta.indexOf(";"));      // "image/png"
        byte[] bytes = java.util.Base64.getDecoder().decode(base64Data);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .body(bytes);
    }
}