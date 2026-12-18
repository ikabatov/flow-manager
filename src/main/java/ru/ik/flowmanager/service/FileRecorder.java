package ru.ik.flowmanager.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.ik.flowmanager.entity.ConversionStatus;
import ru.ik.flowmanager.entity.FileConversionTask;
import ru.ik.flowmanager.entity.Outbox;
import ru.ik.flowmanager.event.ConversionRequestEvent;
import ru.ik.flowmanager.repository.FileConversionTaskRepository;
import ru.ik.flowmanager.repository.OutboxRepository;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileRecorder {

    private final FileConversionTaskRepository fileConversionTaskRepository;
    private final OutboxRepository outboxRepository;
    private final JsonMapper jsonMapper;

    @Transactional
    public FileConversionTask createTask(UUID id, String originalFileName, String sourcePath) {
        FileConversionTask fileConversionTask = new FileConversionTask();
        fileConversionTask.setId(id);
        fileConversionTask.setSourcePath(sourcePath);
        fileConversionTask.setOriginalFileName(originalFileName);
        fileConversionTask.setStatus(ConversionStatus.PROCESSING);
        fileConversionTaskRepository.save(fileConversionTask);

        ConversionRequestEvent requestEvent = new ConversionRequestEvent(id, sourcePath);

        Outbox outbox = new Outbox();
        outbox.setId(id);
        outbox.setAggregate("file-conversion-task");
        outbox.setPayload(jsonMapper.writeValueAsString(requestEvent));
        outboxRepository.save(outbox);

        return fileConversionTask;
    }
}
