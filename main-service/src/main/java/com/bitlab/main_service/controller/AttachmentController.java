package com.bitlab.main_service.controller;

import com.bitlab.main_service.dto.AttachmentDownload;
import com.bitlab.main_service.dto.AttachmentResponse;
import com.bitlab.main_service.service.AttachmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/attachments")
@RequiredArgsConstructor
@Tag(name = "Attachments")
@SecurityRequirement(name = "bearerAuth")
public class AttachmentController {

    private final AttachmentService attachmentService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Attach a file to a lesson (admin or teacher only)")
    public ResponseEntity<AttachmentResponse> upload(@RequestParam("file") MultipartFile file,
                                                     @RequestParam("lessonId") Long lessonId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(attachmentService.upload(file, lessonId));
    }

    @GetMapping("/{id}/download")
    @Operation(summary = "Download an attachment (access to the course is checked)")
    public ResponseEntity<InputStreamResource> download(@PathVariable Long id,
                                                        Authentication authentication) {
        AttachmentDownload file = attachmentService.download(id, authentication);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.name(), StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new InputStreamResource(file.stream()));
    }
}