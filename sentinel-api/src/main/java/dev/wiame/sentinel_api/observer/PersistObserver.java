package dev.wiame.sentinel_api.observer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import dev.wiame.sentinel_api.config.SentinelConfig;
import dev.wiame.sentinel_api.entity.IncidentEntity;
import dev.wiame.sentinel_api.entity.SecurityEventEntity;
import dev.wiame.sentinel_api.model.ScoredEvent;
import dev.wiame.sentinel_api.model.SecurityEvents;
import dev.wiame.sentinel_api.model.Severity;
import dev.wiame.sentinel_api.repository.EventRepository;
import dev.wiame.sentinel_api.repository.IncidentRepository;
import dev.wiame.sentinel_api.service.ResponseService;

@Component
public class PersistObserver implements EventObserver {

    private static final Logger log = LoggerFactory.getLogger(PersistObserver.class);

    private final EventRepository eventRepository;
    private final IncidentRepository incidentRepository;
    private final ResponseService responseService;

    public PersistObserver(EventRepository eventRepository,
                           IncidentRepository incidentRepository,
                           ResponseService responseService) {
        this.eventRepository = eventRepository;
        this.incidentRepository = incidentRepository;
        this.responseService = responseService;
    }

    @Override
    public void onEvent(ScoredEvent scoredEvent) {
        SecurityEvents event = scoredEvent.event();
        SecurityEventEntity entity = new SecurityEventEntity(
                event.rule(),
                event.priority(),
                event.namespace(),
                event.pod(),
                event.time(),
                scoredEvent.severity());
        entity.setRawJson(scoredEvent.rawJson());
        SecurityEventEntity saved = eventRepository.save(entity);

        Severity severity = scoredEvent.severity();
        if (severity == Severity.HIGH || severity == Severity.CRITICAL) {
            IncidentEntity incident = incidentRepository.save(
                new IncidentEntity(saved.getId(), severity));
                if (!SentinelConfig.getInstance().isAutoResponseEnabled()) {
                    return;   
}
            try {
                responseService.respond(incident.getId(), "quarantine", "auto");
            } catch (RuntimeException e) {
                log.warn("Auto-response failed for incident {}: {}", incident.getId(), e.getMessage());
            }
        }
    }
}