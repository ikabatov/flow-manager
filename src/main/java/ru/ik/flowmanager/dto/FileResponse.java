package ru.ik.flowmanager.dto;

import ru.ik.flowmanager.entity.ConversionStatus;

import java.util.UUID;

public record FileResponse(
        UUID id,
        String originalFileName,
        ConversionStatus status
) {
}
