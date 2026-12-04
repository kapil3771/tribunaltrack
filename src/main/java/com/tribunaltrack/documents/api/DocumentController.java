package com.tribunaltrack.documents.api;

import com.tribunaltrack.documents.api.dto.DocumentResponse;
import com.tribunaltrack.documents.api.dto.DocumentVersionResponse;
import com.tribunaltrack.documents.api.dto.ChangeDocumentVisibilityRequest;
import com.tribunaltrack.documents.app.DocumentRetrievalService;
import com.tribunaltrack.documents.app.DocumentUploadService;
import com.tribunaltrack.documents.app.DocumentVersionService;
import com.tribunaltrack.documents.app.DocumentVisibilityService;
import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import com.tribunaltrack.documents.domain.vo.DocumentVisibility;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController @RequestMapping("/api/v1")
public class DocumentController {
 private final DocumentUploadService uploads; private final DocumentRetrievalService retrieval; private final DocumentVersionService lifecycle;
 private final DocumentVisibilityService visibility;
 public DocumentController(DocumentUploadService uploads,DocumentRetrievalService retrieval,DocumentVersionService lifecycle,DocumentVisibilityService visibility){this.uploads=uploads;this.retrieval=retrieval;this.lifecycle=lifecycle;this.visibility=visibility;}
 @GetMapping("/cases/{caseId}/documents") @PreAuthorize("hasAuthority('DOCUMENT_READ')") public List<DocumentResponse> list(@PathVariable Long caseId){return retrieval.list(caseId).stream().map(DocumentResponse::from).toList();}
 @PostMapping(value="/cases/{caseId}/documents",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @PreAuthorize("hasAuthority('DOCUMENT_UPLOAD')") public DocumentVersionResponse upload(@PathVariable Long caseId,@RequestParam String category,@RequestParam String title,@RequestPart MultipartFile file,@AuthenticationPrincipal AuthenticatedPrincipal p)throws java.io.IOException{return DocumentVersionResponse.from(uploads.upload(caseId,DocumentCategory.parse(category),title,file.getOriginalFilename(),file.getContentType(),file.getBytes(),p.userId()));}
 @GetMapping("/documents/{id}") @PreAuthorize("hasAuthority('DOCUMENT_READ')") public DocumentResponse get(@PathVariable Long id){return DocumentResponse.from(retrieval.get(id));}
 @GetMapping("/documents/{id}/versions") @PreAuthorize("hasAuthority('DOCUMENT_READ')") public List<DocumentVersionResponse> versions(@PathVariable Long id){return retrieval.versions(id).stream().map(DocumentVersionResponse::from).toList();}
 @PostMapping(value="/documents/{id}/versions",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @PreAuthorize("hasAuthority('DOCUMENT_VERSION_UPLOAD')") public DocumentVersionResponse version(@PathVariable Long id,@RequestPart MultipartFile file,@AuthenticationPrincipal AuthenticatedPrincipal p)throws java.io.IOException{return DocumentVersionResponse.from(uploads.uploadVersion(id,file.getOriginalFilename(),file.getContentType(),file.getBytes(),p.userId()));}
 @GetMapping("/documents/{id}/versions/{number}/download") @PreAuthorize("hasAuthority('DOCUMENT_READ')") public ResponseEntity<byte[]> download(@PathVariable Long id,@PathVariable int number){var d=retrieval.download(id,number);var headers=new HttpHeaders();headers.setContentType(MediaType.parseMediaType(d.version().mimeType()));headers.setContentDisposition(ContentDisposition.attachment().filename(d.version().originalFilename(),StandardCharsets.UTF_8).build());return ResponseEntity.ok().headers(headers).body(d.content());}
 @DeleteMapping("/documents/{id}") @PreAuthorize("hasAuthority('DOCUMENT_ARCHIVE')") public DocumentResponse archive(@PathVariable Long id){return DocumentResponse.from(lifecycle.archive(id));}
 @PatchMapping("/documents/{id}/visibility") @PreAuthorize("hasAuthority('DOCUMENT_UPLOAD')") public DocumentResponse changeVisibility(@PathVariable Long id,@jakarta.validation.Valid @RequestBody ChangeDocumentVisibilityRequest request,@AuthenticationPrincipal AuthenticatedPrincipal p){return DocumentResponse.from(visibility.changeVisibility(id,DocumentVisibility.parse(request.visibility()),request.insurancePolicyId(),p.userId()));}
}
