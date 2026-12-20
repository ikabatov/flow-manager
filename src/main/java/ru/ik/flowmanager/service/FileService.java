package ru.ik.flowmanager.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.ik.flowmanager.dto.DownloadedFile;
import ru.ik.flowmanager.dto.FileResponse;
import ru.ik.flowmanager.dto.FileStatusResponse;
import ru.ik.flowmanager.entity.ConversionStatus;
import ru.ik.flowmanager.entity.FileConversionTask;
import ru.ik.flowmanager.exception.BadRequestException;
import ru.ik.flowmanager.exception.FileNotReadyException;
import ru.ik.flowmanager.exception.NotFoundException;
import ru.ik.flowmanager.mapper.FileMapper;
import ru.ik.flowmanager.repository.FileConversionTaskRepository;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileService {

    private final FileStorage fileStorage;
    private final FileRecorder fileRecorder;
    private final FileMapper fileMapper;
    private final FileConversionTaskRepository conversionTaskRepository;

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

    public FileStatusResponse getConversionStatus(UUID id) {
        FileConversionTask task = findTaskById(id);
        return fileMapper.toStatusDto(task);
    }

    public DownloadedFile downloadPdfFile(UUID id) {
        FileConversionTask task = findTaskById(id);
        if (task.getStatus() != ConversionStatus.DONE) {
            throw new FileNotReadyException("Файл ещё не готов к скачиванию, текущий статус: " + task.getStatus());
        }
        byte[] content = fileStorage.download(task.getResultPath());
        String pdfFileName = toPdfFileName(task.getOriginalFileName());
        log.info("Сконвертированный файл выдан клиенту: taskId={}, fileName={}", id, pdfFileName);
        return new DownloadedFile(pdfFileName, content);
    }

    private String toPdfFileName(String originalFileName) {
        int dotIndex = originalFileName.lastIndexOf('.');
        String baseName = (dotIndex == -1) ? originalFileName : originalFileName.substring(0, dotIndex);
        return baseName + ".pdf";
    }

    private FileConversionTask findTaskById(UUID id) {
        return conversionTaskRepository.findById(id).orElseThrow(
                () -> new NotFoundException("Файл с id: " + id + " не найден"));
    }
}
