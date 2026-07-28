package com.mcpgateway.management.service;

import com.mcpgateway.common.exception.ValidationException;
import com.mcpgateway.entity.Client;
import com.mcpgateway.management.dto.ClientCreateRequestDto;
import com.mcpgateway.management.dto.ClientSummaryDto;
import com.mcpgateway.repository.ClientRepository;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
public class ClientManagementService {

    private final ClientRepository clientRepository;

    public ClientManagementService(ClientRepository clientRepository) {
        this.clientRepository = clientRepository;
    }

    public Flux<ClientSummaryDto> listAll() {
        return clientRepository.findAll().map(this::toDto);
    }

    public Mono<ClientSummaryDto> create(ClientCreateRequestDto request) {
        if (request.name() == null || request.name().isBlank()) {
            return Mono.error(new ValidationException("Client name must not be blank"));
        }
        Client client = new Client();
        client.setName(request.name().trim());
        client.setDescription(request.description());
        client.setStatus("ACTIVE");
        client.setCreatedAt(LocalDateTime.now());
        return clientRepository.save(client).map(this::toDto);
    }

    private ClientSummaryDto toDto(Client client) {
        return new ClientSummaryDto(client.getId(), client.getName(), client.getStatus());
    }
}
