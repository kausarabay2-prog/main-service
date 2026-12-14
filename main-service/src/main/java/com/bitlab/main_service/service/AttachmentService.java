package com.bitlab.main_service.service;

import com.bitlab.main_service.dto.AttachmentDownload;
import com.bitlab.main_service.dto.AttachmentResponse;
import com.bitlab.main_service.entity.Attachment;
import com.bitlab.main_service.entity.Lesson;
import com.bitlab.main_service.exception.ResourceNotFoundException;
import com.bitlab.main_service.repository.AttachmentRepository;
import com.bitlab.main_service.repository.LessonRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class AttachmentService {

    private static final int MAX_NAME_LENGTH = 255;

    private final AttachmentRepository attachmentRepository;
    private final LessonRepository lessonRepository;
    private final FileService fileService;

    @Transactional
    public AttachmentResponse upload(MultipartFile file, Long lessonId) {
        log.info("Uploading attachment: lessonId={}", lessonId);
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson", lessonId));

        String objectName = fileService.upload(file);

        Attachment attachment = new Attachment();
        attachment.setName(displayName(file));
        attachment.setUrl(objectName);
        attachment.setLesson(lesson);
        Attachment saved = attachmentRepository.save(attachment);

        log.info("Attachment created: id={}, lessonId={}", saved.getId(), lessonId);
        return new AttachmentResponse(saved.getId(), saved.getName(), saved.getUrl(),
                lessonId, saved.getCreatedTime());
    }

    @Transactional(readOnly = true)
    public AttachmentDownload download(Long id, Authentication authentication) {
        Attachment attachment = attachmentRepository.findWithCourseById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment", id));

        Long courseId = attachment.getLesson().getChapter().getCourse().getId();
        if (!hasCourseAccess(authentication, courseId)) {
            throw new AccessDeniedException("No access to the course " + courseId);
        }
        log.debug("Downloading attachment: id={}, courseId={}", id, courseId);
        return new AttachmentDownload(attachment.getName(), fileService.download(attachment.getUrl()));
    }

    /*
     * ADMIN and TEACHER can open every attachment. There is no enrollment (student - course)
     * model yet, so any other authenticated user is allowed too. When enrollments appear,
     * check them in this method.
     */
    private boolean hasCourseAccess(Authentication authentication, Long courseId) {
        boolean privileged = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")
                        || a.getAuthority().equals("ROLE_TEACHER"));
        if (privileged) {
            return true;
        }
        return true;
    }

    private String displayName(MultipartFile file) {
        String original = file.getOriginalFilename();
        String name = original == null ? null : StringUtils.getFilename(StringUtils.cleanPath(original));
        if (name == null || name.isBlank()) {
            name = "file";
        }
        return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name;
    }
}