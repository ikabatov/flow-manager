package ru.ik.flowmanager;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ru.ik.flowmanager.dto.FileStatusResponse;
import ru.ik.flowmanager.entity.ConversionStatus;
import ru.ik.flowmanager.entity.FileConversionTask;
import ru.ik.flowmanager.repository.FileConversionTaskRepository;
import ru.ik.flowmanager.repository.OutboxRepository;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FileRetrievalIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private MinioClient minioClient;

    @Autowired
    private FileConversionTaskRepository fileConversionTaskRepository;

    @Autowired
    private OutboxRepository outboxRepository;

    @Value("${minio.bucket}")
    private String bucket;

    @BeforeEach
    void setUp() {
        outboxRepository.deleteAll();
        fileConversionTaskRepository.deleteAll();
    }

    @Test
    void shouldReturnConversionStatusById() throws Exception {
        UUID taskId = UUID.randomUUID();
        saveTask(taskId, "report.txt", ConversionStatus.FAILED, null, "CONVERSION_FAILED");

        MvcResult result = mockMvc.perform(get("/api/v1/files/{id}", taskId))
                .andExpect(status().isOk())
                .andReturn();

        String json = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        FileStatusResponse response = jsonMapper.readValue(json, FileStatusResponse.class);

        assertThat(response.id()).isEqualTo(taskId);
        assertThat(response.status()).isEqualTo(ConversionStatus.FAILED);
        assertThat(response.errorCode()).isEqualTo("CONVERSION_FAILED");
    }

    @Test
    void shouldReturnNotFoundWhenTaskDoesNotExist() throws Exception {
        mockMvc.perform(get("/api/v1/files/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldDownloadConvertedPdfWhenTaskIsDone() throws Exception {
        UUID taskId = UUID.randomUUID();
        String resultPath = "output/" + taskId + ".pdf";
        byte[] pdfBytes = "test pdf content".getBytes(StandardCharsets.UTF_8);

        uploadToMinio(resultPath, pdfBytes);
        saveTask(taskId, "report.txt", ConversionStatus.DONE, resultPath, null);

        MvcResult result = mockMvc.perform(get("/api/v1/files/{id}/download", taskId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();

        assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(pdfBytes);
    }

    @Test
    void shouldReturnConflictWhenFileIsNotReady() throws Exception {
        UUID taskId = UUID.randomUUID();
        saveTask(taskId, "report.txt", ConversionStatus.PROCESSING, null, null);

        mockMvc.perform(get("/api/v1/files/{id}/download", taskId))
                .andExpect(status().isConflict());
    }

    private void saveTask(UUID taskId,
                          String originalFileName,
                          ConversionStatus status,
                          String resultPath,
                          String errorCode) {
        FileConversionTask task = new FileConversionTask();
        task.setId(taskId);
        task.setOriginalFileName(originalFileName);
        task.setSourcePath("input/" + taskId + ".txt");
        task.setStatus(status);
        task.setResultPath(resultPath);
        task.setErrorCode(errorCode);
        fileConversionTaskRepository.save(task);
    }

    private void uploadToMinio(String objectPath, byte[] content) throws Exception {
        boolean exists = minioClient.bucketExists(BucketExistsArgs.builder()
                .bucket(bucket)
                .build());
        if (!exists) {
            minioClient.makeBucket(MakeBucketArgs.builder()
                    .bucket(bucket)
                    .build());
        }
        try (ByteArrayInputStream in = new ByteArrayInputStream(content)) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectPath)
                    .stream(in, content.length, -1)
                    .contentType(MediaType.APPLICATION_PDF_VALUE)
                    .build());
        }
    }
}
