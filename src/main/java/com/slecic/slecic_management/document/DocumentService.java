package com.slecic.slecic_management.document;

import com.slecic.slecic_management.common.exception.Conflict;
import com.slecic.slecic_management.common.exception.InvalidOperation;
import com.slecic.slecic_management.common.exception.MissingResource;
import com.slecic.slecic_management.employee.EmployeeRepository;
import com.slecic.slecic_management.security.account.UserAccountRepository;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentService {
    public record UploadRequest(String title, String description) {}
    public record MetadataRequest(String title, String description) {}
    public record LinkRequest(DocumentResourceType resourceType, Long resourceId) {}
    public record ShareRequest(Long employeeId, DocumentPermission permission) {}
    public record VersionView(int version, String filename, String mediaType, long size, String sha256, Long uploadedByAccountId, LocalDateTime uploadedAt) {}
    public record LinkView(DocumentResourceType resourceType, Long resourceId) {}
    public record ShareView(Long employeeId, DocumentPermission permission, Long grantedByAccountId, LocalDateTime grantedAt) {}
    public record View(Long id, String title, String description, String originalFilename, String mediaType, long size,
        Long uploadedByAccountId, Long ownerEmployeeId, LocalDateTime uploadedAt, int currentVersion,
        DocumentStatus status, List<LinkView> links, List<ShareView> shares) {}
    public record Download(String filename, String mediaType, byte[] content) {}

    private final DocumentRepository documents;
    private final DocumentVersionRepository versions;
    private final DocumentLinkRepository links;
    private final DocumentShareRepository shares;
    private final DocumentStorage storage;
    private final DocumentStorageProperties properties;
    private final DocumentAccessService access;
    private final com.slecic.slecic_management.security.auth.CurrentUserService current;
    private final UserAccountRepository accounts;
    private final EmployeeRepository employees;
    private final SecurityAuditService audit;

    public DocumentService(DocumentRepository documents, DocumentVersionRepository versions, DocumentLinkRepository links,
        DocumentShareRepository shares, DocumentStorage storage, DocumentStorageProperties properties, DocumentAccessService access,
        com.slecic.slecic_management.security.auth.CurrentUserService current, UserAccountRepository accounts,
        EmployeeRepository employees, SecurityAuditService audit) {
        this.documents = documents; this.versions = versions; this.links = links; this.shares = shares; this.storage = storage;
        this.properties = properties; this.access = access; this.current = current; this.accounts = accounts; this.employees = employees; this.audit = audit;
    }

    @Transactional
    public View upload(UploadRequest request, MultipartFile file) {
        validateMetadata(request.title(), request.description());
        FileInfo info = inspect(file);
        String key = null;
        try {
            key = storage.write(info.content());
            cleanupFileOnRollback(key);
            Document document = new Document();
            document.title = request.title().trim(); document.description = trim(request.description());
            document.uploadedBy = accounts.getReferenceById(current.require().accountId());
            document.owner = current.require().employeeId() == null ? null : employees.getReferenceById(current.require().employeeId());
            documents.saveAndFlush(document);
            saveVersion(document, 1, info, key);
            audit("DOCUMENT_UPLOADED", document, 1, "title=" + document.title);
            return view(document);
        } catch (RuntimeException ex) {
            if (key != null) storage.delete(key);
            throw ex;
        } catch (IOException ex) {
            if (key != null) storage.delete(key);
            throw new InvalidOperation("Cannot store uploaded file");
        }
    }

    @Transactional
    public Page<View> list(String search, DocumentStatus status, DocumentResourceType type, Long resourceId, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new InvalidOperation("Invalid page or size");
        String term = search == null ? null : search.trim().toLowerCase(Locale.ROOT);
        Specification<Document> spec = (root, query, cb) -> {
            var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();
            predicates.add(cb.equal(root.get("status"), status == null ? DocumentStatus.ACTIVE : status));
            if (term != null && !term.isBlank()) {
                String pattern = "%" + term.replace("%", "\\%").replace("_", "\\_") + "%";
                var versionSubquery = query.subquery(Long.class);
                var versionRoot = versionSubquery.from(DocumentVersion.class);
                versionSubquery.select(versionRoot.get("document").get("id"));
                versionSubquery.where(cb.and(cb.equal(versionRoot.get("document"), root), cb.like(cb.lower(versionRoot.get("originalFilename")), pattern, '\\')));
                predicates.add(cb.or(cb.like(cb.lower(root.get("title")), pattern, '\\'), cb.like(cb.lower(root.get("description")), pattern, '\\'), cb.exists(versionSubquery)));
            }
            if (type != null && resourceId != null) {
                var linkSubquery = query.subquery(Long.class);
                var linkRoot = linkSubquery.from(DocumentLink.class);
                linkSubquery.select(linkRoot.get("document").get("id"));
                linkSubquery.where(cb.and(cb.equal(linkRoot.get("document"), root), cb.equal(linkRoot.get("resourceType"), type), cb.equal(linkRoot.get("resourceId"), resourceId)));
                predicates.add(cb.exists(linkSubquery));
            } else if (type != null || resourceId != null) throw new InvalidOperation("resourceType and resourceId must be supplied together");
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        List<Document> allowed = documents.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt")).stream().filter(d -> {
            try { access.assertCanView(d); return true; } catch (org.springframework.security.access.AccessDeniedException denied) { return false; }
        }).toList();
        int from = (int) Math.min((long) page * size, allowed.size()), to = Math.min(from + size, allowed.size());
        List<View> result = allowed.subList(from, to).stream().map(d -> { audit("DOCUMENT_VIEWED", d, d.currentVersion, "list"); return view(d); }).toList();
        return new PageImpl<>(result, PageRequest.of(page, size), allowed.size());
    }

    @Transactional
    public View get(Long id) {
        Document d = require(id); access.assertCanView(d); audit("DOCUMENT_VIEWED", d, d.currentVersion, "details"); return view(d);
    }

    @Transactional
    public Download download(Long id, Integer version) {
        Document d = require(id); access.assertCanView(d);
        if (!current.require().permissionCodes().contains("DOCUMENT_DOWNLOAD") && !shares.existsByDocumentIdAndEmployeeIdAndPermission(id, current.require().employeeId(), DocumentPermission.READ)) {
            throw new org.springframework.security.access.AccessDeniedException("Access denied");
        }
        int number = version == null ? d.currentVersion : version;
        DocumentVersion v = versions.findByDocumentIdAndVersionNumber(id, number).orElseThrow(() -> new MissingResource("Document version not found"));
        try { byte[] data = storage.read(v.storageKey); audit("DOCUMENT_DOWNLOADED", d, number, "download"); return new Download(v.originalFilename, v.mediaType, data); }
        catch (IOException ex) { throw new InvalidOperation("Stored document is unavailable"); }
    }

    @Transactional
    public View update(Long id, MetadataRequest request) {
        validateMetadata(request.title(), request.description()); Document d = require(id); access.assertCanUpdate(d);
        String oldTitle = d.title, oldDescription = d.description;
        d.title = request.title().trim(); d.description = trim(request.description());
        audit("DOCUMENT_UPDATED", d, d.currentVersion, "titleChanged=" + !oldTitle.equals(d.title) + ";descriptionChanged=" + !Objects.equals(oldDescription, d.description)); return view(d);
    }

    @Transactional
    public View uploadVersion(Long id, MultipartFile file) {
        Document d = require(id); access.assertCanUpdate(d); FileInfo info = inspect(file); String key = null;
        try {
            key = storage.write(info.content()); int next = d.currentVersion + 1;
            cleanupFileOnRollback(key);
            saveVersion(d, next, info, key); d.currentVersion = next;
            audit("DOCUMENT_VERSION_UPLOADED", d, next, "version=" + next); return view(d);
        } catch (RuntimeException ex) { if (key != null) storage.delete(key); throw ex; }
        catch (IOException ex) { if (key != null) storage.delete(key); throw new InvalidOperation("Cannot store uploaded file"); }
    }

    @Transactional
    public List<VersionView> history(Long id) {
        Document d = require(id); access.assertCanView(d);
        audit("DOCUMENT_VIEWED", d, d.currentVersion, "versionHistory");
        return versions.findByDocumentIdOrderByVersionNumberDesc(id).stream().map(v -> new VersionView(v.versionNumber, v.originalFilename, v.mediaType, v.fileSize, v.sha256, v.uploadedBy.getId(), v.createdAt)).toList();
    }

    @Transactional
    public View link(Long id, LinkRequest request) {
        Document d = require(id); access.assertCanUpdate(d); access.assertCanLink(request.resourceType(), request.resourceId());
        if (links.findByDocumentIdAndResourceTypeAndResourceId(id, request.resourceType(), request.resourceId()).isPresent()) throw new Conflict("Document is already linked to this resource");
        DocumentLink link = new DocumentLink(); link.document = d; link.resourceType = request.resourceType(); link.resourceId = request.resourceId(); link.linkedBy = accounts.getReferenceById(current.require().accountId()); links.save(link);
        audit("DOCUMENT_ACCESS_CHANGED", d, d.currentVersion, "linked=" + request.resourceType() + ":" + request.resourceId()); return view(d);
    }

    @Transactional
    public View unlink(Long id, DocumentResourceType type, Long resourceId) {
        Document d = require(id); access.assertCanUpdate(d); access.assertCanLink(type, resourceId);
        DocumentLink link = links.findByDocumentIdAndResourceTypeAndResourceId(id, type, resourceId).orElseThrow(() -> new MissingResource("Document link not found")); links.delete(link);
        audit("DOCUMENT_ACCESS_CHANGED", d, d.currentVersion, "unlinked=" + type + ":" + resourceId); return view(d);
    }

    @Transactional
    public View share(Long id, ShareRequest request) {
        Document d = require(id); access.assertCanShare(d);
        if (request.employeeId() == null || request.permission() == null || employees.findById(request.employeeId()).isEmpty()) throw new InvalidOperation("Valid employee and permission are required");
        if (shares.findByDocumentIdAndEmployeeIdAndPermission(id, request.employeeId(), request.permission()).isPresent()) throw new Conflict("Permission already exists");
        DocumentShare share = new DocumentShare(); share.document = d; share.employee = employees.getReferenceById(request.employeeId()); share.permission = request.permission(); share.grantedBy = accounts.getReferenceById(current.require().accountId()); shares.save(share);
        audit("DOCUMENT_SHARED", d, d.currentVersion, "employeeId=" + request.employeeId() + ";permission=" + request.permission()); return view(d);
    }

    @Transactional
    public View revokeShare(Long id, Long employeeId, DocumentPermission permission) {
        Document d = require(id); access.assertCanShare(d);
        DocumentShare share = shares.findByDocumentIdAndEmployeeIdAndPermission(id, employeeId, permission).orElseThrow(() -> new MissingResource("Document permission not found")); shares.delete(share);
        audit("DOCUMENT_ACCESS_CHANGED", d, d.currentVersion, "revokedEmployeeId=" + employeeId + ";permission=" + permission); return view(d);
    }

    @Transactional
    public View deactivate(Long id) {
        Document d = require(id); access.assertCanDeactivate(d);
        if (d.status == DocumentStatus.INACTIVE) throw new Conflict("Document is already inactive");
        d.status = DocumentStatus.INACTIVE; audit("DOCUMENT_DEACTIVATED", d, d.currentVersion, "status=INACTIVE"); return view(d);
    }

    private void saveVersion(Document d, int number, FileInfo info, String key) {
        DocumentVersion v = new DocumentVersion(); v.document = d; v.versionNumber = number; v.originalFilename = info.filename(); v.storageKey = key;
        v.mediaType = info.mediaType(); v.fileSize = info.content().length; v.sha256 = sha256(info.content()); v.uploadedBy = accounts.getReferenceById(current.require().accountId()); versions.save(v);
    }

    private View view(Document d) {
        DocumentVersion currentVersion = versions.findByDocumentIdAndVersionNumber(d.id, d.currentVersion).orElse(null);
        List<LinkView> linkViews = links.findByDocumentId(d.id).stream().map(l -> new LinkView(l.resourceType, l.resourceId)).toList();
        List<ShareView> shareViews = canManageShares(d) ? shares.findByDocumentId(d.id).stream().map(s -> new ShareView(s.employee.getId(), s.permission, s.grantedBy.getId(), s.createdAt)).toList() : List.of();
        return new View(d.id, d.title, d.description, currentVersion == null ? null : currentVersion.originalFilename,
            currentVersion == null ? null : currentVersion.mediaType, currentVersion == null ? 0 : currentVersion.fileSize,
            d.uploadedBy.getId(), d.owner == null ? null : d.owner.getId(), d.createdAt, d.currentVersion, d.status, linkViews, shareViews);
    }
    private Document require(Long id) { return documents.findById(id).orElseThrow(() -> new MissingResource("Document not found")); }
    private void audit(String event, Document d, int version, String details) {
        audit.record(event, current.require().accountId(), null, null, "documentId=" + d.id + ";version=" + version + ";" + details);
    }
    private void validateMetadata(String title, String description) {
        if (title == null || title.isBlank() || title.trim().length() > 200) throw new InvalidOperation("Title is required and must be at most 200 characters");
        if (description != null && description.length() > 2000) throw new InvalidOperation("Description must be at most 2000 characters");
    }
    private String trim(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private boolean canManageShares(Document document) {
        try { access.assertCanShare(document); return true; }
        catch (org.springframework.security.access.AccessDeniedException denied) { return false; }
    }
    private record FileInfo(String filename, String mediaType, byte[] content) {}
    private FileInfo inspect(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new InvalidOperation("A non-empty file is required");
        if (file.getSize() > properties.getMaxFileSize()) throw new InvalidOperation("File exceeds the configured size limit");
        String original = file.getOriginalFilename() == null ? "document" : file.getOriginalFilename().replace('\\', '/');
        String name = java.nio.file.Path.of(original).getFileName().toString();
        if (name.isBlank() || name.length() > 255 || name.chars().anyMatch(Character::isISOControl)) throw new InvalidOperation("Invalid filename");
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        byte[] content;
        try { content = file.getBytes(); } catch (IOException ex) { throw new InvalidOperation("Cannot read uploaded file"); }
        String mediaType;
        if (ext.equals("pdf") && starts(content, "%PDF-".getBytes(StandardCharsets.US_ASCII))) mediaType = "application/pdf";
        else if ((ext.equals("png") && starts(content, new byte[]{(byte)137,80,78,71,13,10,26,10}))) mediaType = "image/png";
        else if ((ext.equals("jpg") || ext.equals("jpeg")) && content.length > 3 && (content[0] & 255) == 255 && (content[1] & 255) == 216 && (content[2] & 255) == 255) mediaType = "image/jpeg";
        else if (ext.equals("txt") && isText(content)) mediaType = "text/plain";
        else throw new InvalidOperation("Unsupported or invalid file type; allowed types are PDF, PNG, JPEG and TXT");
        return new FileInfo(name, mediaType, content);
    }
    private boolean starts(byte[] content, byte[] signature) { if (content.length < signature.length) return false; for (int i=0;i<signature.length;i++) if (content[i] != signature[i]) return false; return true; }
    private boolean isText(byte[] bytes) { for (byte b : bytes) if (b == 0) return false; return true; }
    private String sha256(byte[] content) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content)); }
        catch (Exception ex) { throw new IllegalStateException("SHA-256 unavailable", ex); }
    }
    private void cleanupFileOnRollback(String storageKey) {
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
            new org.springframework.transaction.support.TransactionSynchronization() {
                @Override public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) storage.delete(storageKey);
                }
            });
    }
}
