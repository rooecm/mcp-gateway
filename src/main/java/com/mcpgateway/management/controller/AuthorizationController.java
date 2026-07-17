package com.mcpgateway.management.controller;

import com.mcpgateway.management.dto.AuthorizationCreateRequestDto;
import com.mcpgateway.management.dto.AuthorizationDto;
import com.mcpgateway.management.service.AuthorizationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;

@RestController
@RequestMapping("/manage/authorizations")
public class AuthorizationController {

    private final AuthorizationService authorizationService;

    public AuthorizationController(AuthorizationService authorizationService) {
        this.authorizationService = authorizationService;
    }

    @GetMapping
    public Mono<ResponseEntity<List<AuthorizationDto>>> listAll() {
        return authorizationService.listAll()
                .collectList()
                .map(ResponseEntity::ok);
    }

    @PostMapping
    public Mono<ResponseEntity<AuthorizationDto>> create(
            @RequestBody AuthorizationCreateRequestDto request) {
        return authorizationService.create(request)
                .map(dto -> ResponseEntity.status(HttpStatus.CREATED).body(dto));
    }

    @DeleteMapping("/{id}")
    public Mono<ResponseEntity<Void>> delete(@PathVariable Long id) {
        return authorizationService.delete(id)
                .thenReturn(ResponseEntity.noContent().build());
    }
}
