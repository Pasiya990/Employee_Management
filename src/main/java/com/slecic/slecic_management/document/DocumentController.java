package com.slecic.slecic_management.document;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Validated
@RequestMapping("/api/v1/documents")
public class DocumentController {
    private final DocumentService documents;
    public DocumentController(DocumentService documents) { this.documents = documents; }

    public record MetadataRequest(@NotBlank @Size(max = 200) String title, @Size(max = 2000) String description) {}
    public record LinkRequest(@NotNull DocumentResourceType resourceType, @NotNull Long resourceId) {}
    public record ShareRequest(@NotNull Long employeeId, @NotNull DocumentPermission permission) {}

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('DOCUMENT_UPLOAD')")
    public DocumentService.View upload(@RequestParam @NotBlank @Size(max = 200) String title,
        @RequestParam(required = false) @Size(max = 2000) String description, @RequestPart("file") MultipartFile file) {
        return documents.upload(new DocumentService.UploadRequest(title, description), file);
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public Page<DocumentService.View> list(@RequestParam(required = false) String search,
        @RequestParam(required = false) DocumentStatus status,
        @RequestParam(required = false) DocumentResourceType resourceType,
        @RequestParam(required = false) Long resourceId,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return documents.list(search, status, resourceType, resourceId, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public DocumentService.View get(@PathVariable Long id) { return documents.get(id); }

    @GetMapping("/{id}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ByteArrayResource> download(@PathVariable Long id, @RequestParam(required = false) Integer version) {
        DocumentService.Download file = documents.download(id, version);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.mediaType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, org.springframework.http.ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8).build().toString())
            .contentLength(file.content().length).body(new ByteArrayResource(file.content()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public DocumentService.View update(@PathVariable Long id, @Valid @RequestBody MetadataRequest request) {
        return documents.update(id, new DocumentService.MetadataRequest(request.title(), request.description()));
    }

    @PostMapping(value = "/{id}/versions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    public DocumentService.View version(@PathVariable Long id, @RequestPart("file") MultipartFile file) { return documents.uploadVersion(id, file); }

    @GetMapping("/{id}/versions")
    @PreAuthorize("isAuthenticated()")
    public List<DocumentService.VersionView> history(@PathVariable Long id) { return documents.history(id); }

    @PutMapping("/{id}/links")
    @PreAuthorize("isAuthenticated()")
    public DocumentService.View link(@PathVariable Long id, @Valid @RequestBody LinkRequest request) {
        return documents.link(id, new DocumentService.LinkRequest(request.resourceType(), request.resourceId()));
    }

    @DeleteMapping("/{id}/links/{resourceType}/{resourceId}")
    @PreAuthorize("isAuthenticated()")
    public DocumentService.View unlink(@PathVariable Long id, @PathVariable DocumentResourceType resourceType, @PathVariable Long resourceId) {
        return documents.unlink(id, resourceType, resourceId);
    }

    @PutMapping("/{id}/shares")
    @PreAuthorize("isAuthenticated()")
    public DocumentService.View share(@PathVariable Long id, @Valid @RequestBody ShareRequest request) {
        return documents.share(id, new DocumentService.ShareRequest(request.employeeId(), request.permission()));
    }

    @DeleteMapping("/{id}/shares/{employeeId}/{permission}")
    @PreAuthorize("isAuthenticated()")
    public DocumentService.View revokeShare(@PathVariable Long id, @PathVariable Long employeeId, @PathVariable DocumentPermission permission) {
        return documents.revokeShare(id, employeeId, permission);
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("isAuthenticated()")
    public DocumentService.View deactivate(@PathVariable Long id) { return documents.deactivate(id); }
}
