package ru.ik.flowmanager;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ru.ik.flowmanager.dto.FileResponse;
import ru.ik.flowmanager.entity.ConversionStatus;
import ru.ik.flowmanager.entity.FileConversionTask;
import ru.ik.flowmanager.entity.Outbox;
import ru.ik.flowmanager.event.ConversionRequestEvent;
import ru.ik.flowmanager.repository.FileConversionTaskRepository;
import ru.ik.flowmanager.repository.OutboxRepository;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FileUploadIntegrationTest extends BaseIntegrationTest {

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
    void shouldUploadFileAndPublishEvent() throws Exception {
        // 1. Готовим файл в памяти
        byte[] content = "Hello FlowManager!".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                content
        );

        // 2. Отправляем POST /api/v1/files и проверяем HTTP-статус 202 Accepted
        MvcResult result = mockMvc.perform(multipart("/api/v1/files").file(file))
                .andExpect(status().isAccepted())
                .andReturn();

        // 3. Читаем JSON-ответ обратно в FileResponse и проверяем поля
        String responseJson = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        FileResponse response = jsonMapper.readValue(responseJson, FileResponse.class);

        UUID taskId = response.id();
        String expectedSourcePath = "input/" + taskId + ".txt";

        assertThat(taskId).isNotNull();
        assertThat(response.originalFileName()).isEqualTo("test.txt");
        assertThat(response.status()).isEqualTo(ConversionStatus.PROCESSING);

        // 4. Проверяем запись в БД (file_conversion_task)
        FileConversionTask savedTask = fileConversionTaskRepository.findById(taskId).orElseThrow();
        assertThat(savedTask.getOriginalFileName()).isEqualTo("test.txt");
        assertThat(savedTask.getSourcePath()).isEqualTo(expectedSourcePath);
        assertThat(savedTask.getStatus()).isEqualTo(ConversionStatus.PROCESSING);
        assertThat(savedTask.getResultPath()).isNull();

        // 5. Проверяем, что файл реально лежит в MinIO с теми же байтами
        assertThat(downloadFromMinio(expectedSourcePath)).isEqualTo(content);

        // 6. Ждём, пока OutboxPoller отправит событие в Kafka и проставит publishedAt
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            Outbox outbox = outboxRepository.findById(taskId).orElseThrow();
            assertThat(outbox.getPublishedAt()).isNotNull();
        });

        Outbox publishedOutbox = outboxRepository.findById(taskId).orElseThrow();
        ConversionRequestEvent event = jsonMapper.readValue(
                publishedOutbox.getPayload(),
                ConversionRequestEvent.class
        );
        assertThat(event.eventId()).isEqualTo(taskId);
        assertThat(event.sourcePath()).isEqualTo(expectedSourcePath);
    }

    @Test
    void shouldReturnBadRequestWhenFileIsEmpty() throws Exception {

        byte[] content = new byte[0];
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "empty.txt",
                MediaType.TEXT_PLAIN_VALUE,
                content);

        mockMvc.perform(multipart("/api/v1/files").file(emptyFile))
                .andExpect(status().isBadRequest());

        assertThat(outboxRepository.count()).isEqualTo(0);
        assertThat(fileConversionTaskRepository.count()).isEqualTo(0);
    }

    private byte[] downloadFromMinio(String objectPath) throws Exception {
        try (InputStream in = minioClient.getObject(
                GetObjectArgs.builder()
                        .bucket(bucket)
                        .object(objectPath)
                        .build())) {
            return in.readAllBytes();
        }
    }
}
