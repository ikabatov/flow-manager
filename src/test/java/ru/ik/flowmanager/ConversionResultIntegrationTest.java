package ru.ik.flowmanager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import ru.ik.flowmanager.entity.ConversionStatus;
import ru.ik.flowmanager.entity.FileConversionTask;
import ru.ik.flowmanager.event.ConversionResultEvent;
import ru.ik.flowmanager.repository.FileConversionTaskRepository;
import ru.ik.flowmanager.repository.OutboxRepository;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class ConversionResultIntegrationTest extends BaseIntegrationTest {

    private static final String RESULTS_TOPIC = "file-conversion-results";

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private FileConversionTaskRepository fileConversionTaskRepository;

    @Autowired
    private OutboxRepository outboxRepository;

    @Autowired
    private JsonMapper jsonMapper;

    @BeforeEach
    void setUp() {
        outboxRepository.deleteAll();
        fileConversionTaskRepository.deleteAll();
    }

    @Test
    void shouldUpdateTaskToDoneWhenSuccessResultReceived() throws Exception {
        UUID taskId = UUID.randomUUID();
        String expectedResultPath = "output/" + taskId + ".pdf";
        saveProcessingTask(taskId);

        ConversionResultEvent event = new ConversionResultEvent(
                UUID.randomUUID(),
                taskId,
                ConversionStatus.DONE,
                expectedResultPath,
                null
        );
        sendResultEvent(event);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            FileConversionTask updated = fileConversionTaskRepository.findById(taskId).orElseThrow();
            assertThat(updated.getStatus()).isEqualTo(ConversionStatus.DONE);
            assertThat(updated.getResultPath()).isEqualTo(expectedResultPath);
            assertThat(updated.getErrorCode()).isNull();
        });
    }

    @Test
    void shouldUpdateTaskToFailedWhenErrorResultReceived() throws Exception {
        UUID taskId = UUID.randomUUID();
        saveProcessingTask(taskId);

        ConversionResultEvent event = new ConversionResultEvent(
                UUID.randomUUID(),
                taskId,
                ConversionStatus.FAILED,
                null,
                "CONVERSION_FAILED"
        );
        sendResultEvent(event);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            FileConversionTask updated = fileConversionTaskRepository.findById(taskId).orElseThrow();
            assertThat(updated.getStatus()).isEqualTo(ConversionStatus.FAILED);
            assertThat(updated.getResultPath()).isNull();
            assertThat(updated.getErrorCode()).isEqualTo("CONVERSION_FAILED");
        });
    }

    private void saveProcessingTask(UUID taskId) {
        FileConversionTask task = new FileConversionTask();
        task.setId(taskId);
        task.setOriginalFileName("test.txt");
        task.setSourcePath("input/" + taskId + ".txt");
        task.setStatus(ConversionStatus.PROCESSING);
        fileConversionTaskRepository.save(task);
    }

    private void sendResultEvent(ConversionResultEvent event) throws Exception {
        String key = event.requestEventId().toString();
        String json = jsonMapper.writeValueAsString(event);
        kafkaTemplate.send(RESULTS_TOPIC, key, json).get();
    }
}
