package ru.ik.flowmanager.event;

import java.util.UUID;

public record ConversionRequestEvent(UUID eventId, String sourcePath) {
}
