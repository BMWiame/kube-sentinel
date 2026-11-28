package dev.wiame.sentinel_api.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dev.wiame.sentinel_api.config.SentinelConfig;
import dev.wiame.sentinel_api.entity.IncidentEntity;
import dev.wiame.sentinel_api.entity.SecurityEventEntity;
import dev.wiame.sentinel_api.model.IncidentStatus;
import dev.wiame.sentinel_api.repository.EventRepository;
import dev.wiame.sentinel_api.repository.IncidentRepository;
import dev.wiame.sentinel_api.response.ClusterGateway;
import dev.wiame.sentinel_api.response.QuarantinePodCommand;
import dev.wiame.sentinel_api.response.ResponseCommand;

@Service
public class ResponseService {

    private static final String UNKNOWN = "unknown";

    private final IncidentRepository incidentRepo;
    private final EventRepository eventRepo;
    private final ClusterGateway gateway;

    public ResponseService(IncidentRepository incidentRepo,
                           EventRepository eventRepo,
                           ClusterGateway gateway) {
        this.incidentRepo = incidentRepo;
        this.eventRepo = eventRepo;
        this.gateway = gateway;
    }

    @Transactional
    public IncidentEntity respond(Long incidentId, String action) {
        IncidentEntity incident = incidentRepo.findById(incidentId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Incident " + incidentId + " not found"));

        SecurityEventEntity event = eventRepo.findById(incident.getEventId())
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Event not found for incident " + incidentId));

        String namespace = event.getNamespace();
        String pod = event.getPod();

        if (UNKNOWN.equals(namespace) || UNKNOWN.equals(pod)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Incident has no pod/namespace to act on");
        }

        if (!SentinelConfig.getInstance().mayActOn(namespace)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Sentinel may not act on namespace " + namespace);
        }

        ResponseCommand command = new QuarantinePodCommand(gateway, namespace, pod);

        switch (action) {
            case "quarantine" -> {
                command.execute();
                incident.setStatus(IncidentStatus.QUARANTINED);
            }
            case "undo" -> {
                command.undo();
                incident.setStatus(IncidentStatus.OPEN);
            }
            default -> throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Unknown action: " + action);
        }
        return incidentRepo.save(incident);
    }
}