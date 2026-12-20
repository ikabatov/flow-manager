package ru.ik.flowmanager.dto;

import ru.ik.flowmanager.entity.ConversionStatus;

import java.util.UUID;

public record FileStatusResponse(
        UUID id,
        ConversionStatus status,
        String errorCode
) {
}
