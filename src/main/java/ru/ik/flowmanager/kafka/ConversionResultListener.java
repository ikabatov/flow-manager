package ru.ik.flowmanager.kafka;

import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.ik.flowmanager.event.ConversionResultEvent;
import ru.ik.flowmanager.service.FileRecorder;

@Component
@RequiredArgsConstructor
public class ConversionResultListener {

    private final FileRecorder fileRecorder;

    @KafkaListener(topics = "file-conversion-results")
    public void onMessage(ConversionResultEvent resultEvent) {
        fileRecorder.updateTask(resultEvent);
    }
}
