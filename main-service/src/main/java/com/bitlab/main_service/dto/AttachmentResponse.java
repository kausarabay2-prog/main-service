package com.bitlab.main_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "File attached to a lesson")
public record AttachmentResponse(Long id, String name, String url,
                                 Long lessonId, LocalDateTime createdTime) {
}