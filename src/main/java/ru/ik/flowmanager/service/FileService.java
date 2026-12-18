package ru.ik.flowmanager.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.ik.flowmanager.dto.FileResponse;
import ru.ik.flowmanager.entity.FileConversionTask;
import ru.ik.flowmanager.exception.BadRequestException;
import ru.ik.flowmanager.mapper.FileMapper;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileService {

    private final FileStorage fileStorage;
    private final FileRecorder fileRecorder;
    private final FileMapper fileMapper;

    public FileResponse uploadFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BadRequestException("Файл не может быть пустым.");
        }

        String originalFileName = file.getOriginalFilename();
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new BadRequestException("Имя файла не может быть пустым");
        }

        UUID id = UUID.randomUUID();
        String sourcePath = fileStorage.upload(file, id);
        FileConversionTask fileConversionTask = fileRecorder.createTask(id, originalFileName, sourcePath);
        log.info("Файл принят в обработку: taskId={}, fileName={}, sourcePath={}", id, originalFileName, sourcePath);
        return fileMapper.toDto(fileConversionTask);
    }
}
