package dev.wiame.sentinel_api.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import dev.wiame.sentinel_api.config.SentinelConfig;
import dev.wiame.sentinel_api.entity.AuditLogEntity;
import dev.wiame.sentinel_api.entity.IncidentEntity;
import dev.wiame.sentinel_api.entity.SecurityEventEntity;
import dev.wiame.sentinel_api.model.IncidentStatus;
import dev.wiame.sentinel_api.repository.AuditLogRepository;
import dev.wiame.sentinel_api.repository.EventRepository;
import dev.wiame.sentinel_api.repository.IncidentRepository;
import dev.wiame.sentinel_api.response.ClusterGateway;
import dev.wiame.sentinel_api.response.QuarantinePodCommand;
import dev.wiame.sentinel_api.response.ResponseCommand;

@Service
public class ResponseService {

    private static final String UNKNOWN = "unknown";
    private static final String AUTO = "auto";
    private final IncidentRepository incidentRepo;
    private final EventRepository eventRepo;
    private final AuditLogRepository auditRepo;
    private final ClusterGateway gateway;
    
    public ResponseService(IncidentRepository incidentRepo,
                           EventRepository eventRepo,
                           AuditLogRepository auditRepo,
                           ClusterGateway gateway) {
        this.incidentRepo = incidentRepo;
        this.eventRepo = eventRepo;
        this.auditRepo = auditRepo;
        this.gateway = gateway;
    }

    
    public IncidentEntity respond(Long incidentId, String action, String actor) {
        String namespace = UNKNOWN;
        String pod = UNKNOWN;
        String result = "ERROR";

        try {
            IncidentEntity incident = incidentRepo.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Incident " + incidentId + " not found"));

            SecurityEventEntity event = eventRepo.findById(incident.getEventId())
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Event not found for incident " + incidentId));

            namespace = event.getNamespace();
            pod = event.getPod();

            if (UNKNOWN.equals(namespace) || UNKNOWN.equals(pod)) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Incident has no pod/namespace to act on");
            }
            if (SentinelConfig.getInstance().isExcluded(namespace)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Namespace " + namespace + " is excluded from automated response");
            }

            if (!SentinelConfig.getInstance().mayActOn(namespace)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Sentinel may not act on namespace " + namespace);
            }
            if (AUTO.equals(actor) && SentinelConfig.getInstance().isDryRun()){
                result = "DRY_RUN";
                return incident;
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

            IncidentEntity saved = incidentRepo.save(incident);
            result = "SUCCESS";
            return saved;

        } catch (ResponseStatusException e) {
            result = "REFUSED";
            throw e;
        } finally {
            auditRepo.save(new AuditLogEntity(actor, action, namespace, pod, incidentId, result));
        }
    }
}