package com.bitlab.main_service.service;

import com.bitlab.main_service.exception.BadRequestException;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileServiceTest {

    @Mock
    private MinioClient minioClient;

    @InjectMocks
    private FileService fileService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(fileService, "bucket", "lms-files");
    }

    @Test
    @DisplayName("upload stores the file in MinIO and returns a unique name that keeps the extension")
    void upload_validFile_returnsObjectNameWithExtension() throws Exception {
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);
        MockMultipartFile file = new MockMultipartFile(
                "file", "report.pdf", "application/pdf", "hello".getBytes());

        String objectName = fileService.upload(file);

        assertTrue(objectName.endsWith(".pdf"));
        assertNotEquals("report.pdf", objectName);
        verify(minioClient).putObject(any(PutObjectArgs.class));
    }

    @Test
    @DisplayName("upload throws BadRequestException and does not touch MinIO when the file is empty")
    void upload_emptyFile_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", new byte[0]);

        assertThrows(BadRequestException.class, () -> fileService.upload(file));

        verifyNoInteractions(minioClient);
    }

    @Test
    @DisplayName("upload wraps MinIO errors into IllegalStateException")
    void upload_minioFails_throwsIllegalState() throws Exception {
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);
        when(minioClient.putObject(any(PutObjectArgs.class))).thenThrow(new RuntimeException("boom"));
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());

        IllegalStateException ex =
                assertThrows(IllegalStateException.class, () -> fileService.upload(file));

        assertEquals("Could not upload file", ex.getMessage());
    }

    @Test
    @DisplayName("download returns the stream of the stored object")
    void download_existingFile_returnsStream() throws Exception {
        GetObjectResponse response = mock(GetObjectResponse.class);
        when(minioClient.getObject(any(GetObjectArgs.class))).thenReturn(response);

        InputStream result = fileService.download("abc.pdf");

        assertSame(response, result);
    }
}