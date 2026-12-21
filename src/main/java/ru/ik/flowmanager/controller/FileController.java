package ru.ik.flowmanager.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.ik.flowmanager.dto.DownloadedFile;
import ru.ik.flowmanager.dto.FileResponse;
import ru.ik.flowmanager.dto.FileStatusResponse;
import ru.ik.flowmanager.service.FileService;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/files")
@Tag(name = "File", description = "Управление файлом")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Загрузить файл")
    public FileResponse uploadFile(@RequestParam("file") MultipartFile file) {
        return fileService.uploadFile(file);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить статус конвертации")
    public FileStatusResponse getConversionStatus(@PathVariable UUID id) {
        return fileService.getConversionStatus(id);
    }

    @GetMapping("/{id}/download")
    @Operation(summary = "Скачать PDF файл")
    public ResponseEntity<byte[]> downloadPdfFile(@PathVariable UUID id) {
        DownloadedFile downloadedFile = fileService.downloadPdfFile(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(downloadedFile.fileName(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(downloadedFile.content());
    }
}
