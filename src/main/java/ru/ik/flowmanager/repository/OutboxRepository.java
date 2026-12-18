package ru.ik.flowmanager.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.ik.flowmanager.entity.Outbox;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<Outbox, UUID> {

    List<Outbox> findByPublishedAtIsNullOrderByCreatedAtAsc();
}
