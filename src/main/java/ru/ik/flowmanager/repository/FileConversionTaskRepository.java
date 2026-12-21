package ru.ik.flowmanager.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.ik.flowmanager.entity.FileConversionTask;

import java.util.UUID;

public interface FileConversionTaskRepository extends JpaRepository<FileConversionTask, UUID> {
}
