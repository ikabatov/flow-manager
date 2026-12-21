package ru.ik.flowmanager.event;

import ru.ik.flowmanager.entity.ConversionStatus;

import java.util.UUID;

public record ConversionResultEvent(
        UUID eventId,
        UUID requestEventId,
        ConversionStatus status,
        String resultPath,
        String errorCode) {
}
