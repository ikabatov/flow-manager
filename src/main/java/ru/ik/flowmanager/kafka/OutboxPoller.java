package ru.ik.flowmanager.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.ik.flowmanager.entity.Outbox;
import ru.ik.flowmanager.repository.OutboxRepository;

import java.time.OffsetDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPoller {

    private static final String TOPIC = "file-conversion-requests";
    private final OutboxRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Scheduled(fixedDelay = 1000)
    @SchedulerLock(name = "outboxPoller", lockAtLeastFor = "PT1S", lockAtMostFor = "PT30S")
    public void publish() {
        List<Outbox> events = outboxRepository.findByPublishedAtIsNullOrderByCreatedAtAsc();
        for (Outbox event : events) {
            try {
                kafkaTemplate.send(TOPIC, event.getId().toString(), event.getPayload()).get();
                event.setPublishedAt(OffsetDateTime.now());
                outboxRepository.save(event);
                log.info("Событие отправлено в Kafka: taskId={}, topic={}", event.getId(), TOPIC);
            } catch (Exception ex) {
                log.error("Не удалось отправить событие {}", event.getId(), ex);
                break;
            }
        }
    }
}
