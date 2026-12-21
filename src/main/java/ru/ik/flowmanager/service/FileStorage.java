package ru.ik.flowmanager.service;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.ik.flowmanager.exception.FileStorageException;

import java.io.InputStream;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileStorage {

    private final MinioClient minioClient;

    @Value("${minio.bucket}")
    private String bucket;

    public String upload(MultipartFile file, UUID id) {
        String sourcePath = createPathForUpload(file, id);

        try (InputStream inputStream = file.getInputStream()) {
            String contentType = file.getContentType();
            if (contentType == null || contentType.isBlank()) {
                contentType = "application/octet-stream";
            }
            ensureBucketExists();

            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(sourcePath)
                            .stream(inputStream, file.getSize(), -1)
                            .contentType(contentType)
                            .build());
            return sourcePath;
        } catch (Exception ex) {
            throw new FileStorageException("Не удалось загрузить файл " + sourcePath, ex);
        }
    }

    public byte[] download(String path) {
        try (InputStream in = minioClient.getObject(
                GetObjectArgs.builder()
                        .bucket(bucket)
                        .object(path)
                        .build())) {
            return in.readAllBytes();
        } catch (Exception ex) {
            throw new FileStorageException("Не удалось скачать файл " + path, ex);
        }
    }

    private void ensureBucketExists() throws Exception {
        boolean exists = minioClient.bucketExists(
                BucketExistsArgs.builder()
                        .bucket(bucket)
                        .build());
        if (!exists) {
            minioClient.makeBucket(
                    MakeBucketArgs.builder()
                            .bucket(bucket)
                            .build());
        }
    }

    private String createPathForUpload(MultipartFile file, UUID id) {
        String extension = getExtension(file.getOriginalFilename());
        return "input/" + id + extension;
    }

    private String getExtension(String fileName) {
        if (fileName == null) {
            return "";
        }

        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex == -1) {
            return "";
        }
        return fileName.substring(dotIndex);
    }
}
