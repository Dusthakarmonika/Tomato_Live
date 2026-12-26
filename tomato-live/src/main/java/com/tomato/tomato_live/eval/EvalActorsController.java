package com.tomato.tomato_live.eval;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/eval")
public class EvalActorsController {

    private final EvalActorsService evalActorsService;

    @Value("${eval.enabled:false}")
    private boolean evalEnabled;

    public EvalActorsController(EvalActorsService evalActorsService) {
        this.evalActorsService = evalActorsService;
    }

    @PostMapping("/actors")
    public ResponseEntity<EvalActorsResponse> createActors(
            @Valid @RequestBody EvalActorsRequest request) {

        if (!evalEnabled) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        return ResponseEntity.ok(evalActorsService.createActors(request));
    }
}