package com.bitlab.main_service.service;

import com.bitlab.main_service.dto.AttachmentDownload;
import com.bitlab.main_service.dto.AttachmentResponse;
import com.bitlab.main_service.entity.Attachment;
import com.bitlab.main_service.entity.Chapter;
import com.bitlab.main_service.entity.Course;
import com.bitlab.main_service.entity.Lesson;
import com.bitlab.main_service.exception.ResourceNotFoundException;
import com.bitlab.main_service.repository.AttachmentRepository;
import com.bitlab.main_service.repository.LessonRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {

    @Mock AttachmentRepository attachmentRepository;
    @Mock LessonRepository lessonRepository;
    @Mock FileService fileService;
    @InjectMocks AttachmentService attachmentService;

    private final Authentication student = new UsernamePasswordAuthenticationToken(
            "student1", "n/a", List.of(new SimpleGrantedAuthority("ROLE_USER")));

    @Test
    void upload_savesAttachmentWithNameAndObjectName() {
        Lesson lesson = new Lesson();
        lesson.setId(5L);
        MockMultipartFile file = new MockMultipartFile("file", "report.pdf", "application/pdf", "data".getBytes());
        when(lessonRepository.findById(5L)).thenReturn(Optional.of(lesson));
        when(fileService.upload(file)).thenReturn("uuid.pdf");
        when(attachmentRepository.save(any(Attachment.class))).thenAnswer(inv -> {
            Attachment a = inv.getArgument(0);
            a.setId(1L);
            return a;
        });

        AttachmentResponse response = attachmentService.upload(file, 5L);

        assertEquals(1L, response.id());
        assertEquals("report.pdf", response.name());
        assertEquals("uuid.pdf", response.url());
        assertEquals(5L, response.lessonId());
    }

    @Test
    void upload_lessonNotFound_throwsAndDoesNotTouchStorage() {
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());
        when(lessonRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> attachmentService.upload(file, 99L));
        verifyNoInteractions(fileService);
    }

    @Test
    void download_returnsNameAndStream() {
        Attachment attachment = attachmentWithCourse();
        when(attachmentRepository.findWithCourseById(1L)).thenReturn(Optional.of(attachment));
        when(fileService.download("uuid.pdf")).thenReturn(new ByteArrayInputStream("data".getBytes()));

        AttachmentDownload result = attachmentService.download(1L, student);

        assertEquals("report.pdf", result.name());
        assertNotNull(result.stream());
    }

    @Test
    void download_notFound_throws() {
        when(attachmentRepository.findWithCourseById(7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> attachmentService.download(7L, student));
        verifyNoInteractions(fileService);
    }

    private Attachment attachmentWithCourse() {
        Course course = new Course();
        course.setId(3L);
        Chapter chapter = new Chapter();
        chapter.setCourse(course);
        Lesson lesson = new Lesson();
        lesson.setChapter(chapter);
        Attachment attachment = new Attachment();
        attachment.setId(1L);
        attachment.setName("report.pdf");
        attachment.setUrl("uuid.pdf");
        attachment.setLesson(lesson);
        return attachment;
    }
}