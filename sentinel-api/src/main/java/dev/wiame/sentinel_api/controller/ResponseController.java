package dev.wiame.sentinel_api.controller;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dev.wiame.sentinel_api.entity.IncidentEntity;
import dev.wiame.sentinel_api.service.ResponseService;

@RestController
@RequestMapping("/api/incidents")
public class ResponseController {

    private static final String ANONYMOUS = "anonymous";

    private final ResponseService responseService;

    public ResponseController(ResponseService responseService) {
        this.responseService = responseService;
    }

    @PostMapping("/{id}/respond")
    public IncidentEntity respond(@PathVariable Long id,
                                  @RequestParam String action,
                                  @RequestHeader(value = "X-Operator", required = false) String operator) {
        String actor = (operator == null || operator.isBlank()) ? ANONYMOUS : operator.trim();
        return responseService.respond(id, action, actor);
    }
}