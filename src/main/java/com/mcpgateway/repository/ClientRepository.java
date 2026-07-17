package com.mcpgateway.repository;

import com.mcpgateway.entity.Client;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

public interface ClientRepository extends ReactiveCrudRepository<Client, Long> {

    Flux<Client> findByStatus(String status);
}
