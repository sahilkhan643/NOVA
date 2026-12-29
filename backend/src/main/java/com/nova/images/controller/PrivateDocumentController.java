package com.nova.images.controller;

import com.nova.images.dto.PrivateDocumentDownloadResponse;
import com.nova.images.dto.PrivateDocumentResponse;
import com.nova.images.service.MediaAssetService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/users/me/documents")
public class PrivateDocumentController {
    private final MediaAssetService media;

    public PrivateDocumentController(MediaAssetService media) { this.media = media; }

    @GetMapping
    public List<PrivateDocumentResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return media.privateDocuments(userId(jwt));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PrivateDocumentResponse upload(@AuthenticationPrincipal Jwt jwt,
                                          @RequestParam("file") MultipartFile file,
                                          @RequestParam("title") String title) {
        return media.uploadPrivateDocument(userId(jwt), file, title);
    }

    @GetMapping("/{documentId}/download")
    public PrivateDocumentDownloadResponse download(@AuthenticationPrincipal Jwt jwt, @PathVariable long documentId) {
        return media.privateDocumentDownload(userId(jwt), documentId);
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable long documentId) {
        media.deletePrivateDocument(userId(jwt), documentId);
    }

    private long userId(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
}
