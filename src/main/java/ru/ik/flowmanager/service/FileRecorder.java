package ru.ik.flowmanager.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.ik.flowmanager.entity.ConversionStatus;
import ru.ik.flowmanager.entity.FileConversionTask;
import ru.ik.flowmanager.entity.Outbox;
import ru.ik.flowmanager.event.ConversionRequestEvent;
import ru.ik.flowmanager.event.ConversionResultEvent;
import ru.ik.flowmanager.repository.FileConversionTaskRepository;
import ru.ik.flowmanager.repository.OutboxRepository;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class FileRecorder {

    private final FileConversionTaskRepository conversionTaskRepository;
    private final OutboxRepository outboxRepository;
    private final JsonMapper jsonMapper;

    @Transactional
    public FileConversionTask createTask(UUID id, String originalFileName, String sourcePath) {
        FileConversionTask conversionTask = new FileConversionTask();
        conversionTask.setId(id);
        conversionTask.setSourcePath(sourcePath);
        conversionTask.setOriginalFileName(originalFileName);
        conversionTask.setStatus(ConversionStatus.PROCESSING);
        conversionTaskRepository.save(conversionTask);

        ConversionRequestEvent requestEvent = new ConversionRequestEvent(id, sourcePath);

        Outbox outbox = new Outbox();
        outbox.setId(id);
        outbox.setAggregate("file-conversion-task");
        outbox.setPayload(jsonMapper.writeValueAsString(requestEvent));
        outboxRepository.save(outbox);

        return conversionTask;
    }

    @Transactional
    public void updateTask(ConversionResultEvent resultEvent) {
        Optional<FileConversionTask> optionalTask = conversionTaskRepository.findById(resultEvent.requestEventId());
        if (optionalTask.isEmpty()) {
            log.warn("Задача не найдена: requestEventId={}", resultEvent.requestEventId());
            return;
        }
        FileConversionTask task = optionalTask.get();
        if (task.getStatus() != ConversionStatus.PROCESSING) {
            log.info("Дубликат события, задача уже обработана: taskId={}, currentStatus={}",
                    task.getId(), task.getStatus());
            return;
        }
        task.setStatus(resultEvent.status());
        task.setResultPath(resultEvent.resultPath());
        task.setErrorCode(resultEvent.errorCode());
        log.info("Статус задачи обновлён: taskId={}, status={}, resultPath={}",
                task.getId(), task.getStatus(), task.getResultPath());
    }
}
