package com.mcpgateway.management.service;

import com.mcpgateway.common.exception.ResourceNotFoundException;
import com.mcpgateway.entity.SecurityPolicyEntity;
import com.mcpgateway.management.dto.PolicyCreateRequestDto;
import com.mcpgateway.management.dto.PolicyDto;
import com.mcpgateway.repository.SecurityPolicyRepository;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
public class PolicyManagementService {

    private final SecurityPolicyRepository securityPolicyRepository;

    public PolicyManagementService(SecurityPolicyRepository securityPolicyRepository) {
        this.securityPolicyRepository = securityPolicyRepository;
    }

    public Flux<PolicyDto> listAll() {
        return securityPolicyRepository.findAll().map(this::toDto);
    }

    public Mono<PolicyDto> create(PolicyCreateRequestDto request) {
        SecurityPolicyEntity policy = new SecurityPolicyEntity();
        policy.setApiKeyId(request.apiKeyId());
        policy.setName(request.name());
        policy.setType(request.type());
        policy.setConfig(request.config());
        policy.setPriority(request.priority() != null ? request.priority() : 100);
        policy.setEnabled(request.enabled() != null ? request.enabled() : true);
        policy.setCreatedAt(LocalDateTime.now());
        return securityPolicyRepository.save(policy).map(this::toDto);
    }

    public Mono<PolicyDto> update(Long id, PolicyCreateRequestDto request) {
        return securityPolicyRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Policy not found: " + id)))
                .flatMap(policy -> {
                    policy.setApiKeyId(request.apiKeyId());
                    policy.setName(request.name());
                    policy.setType(request.type());
                    policy.setConfig(request.config());
                    policy.setPriority(request.priority());
                    policy.setEnabled(request.enabled());
                    return securityPolicyRepository.save(policy).map(this::toDto);
                });
    }

    public Mono<Void> delete(Long id) {
        return securityPolicyRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Policy not found: " + id)))
                .flatMap(policy -> securityPolicyRepository.deleteById(id));
    }

    private PolicyDto toDto(SecurityPolicyEntity policy) {
        return new PolicyDto(
                policy.getId(),
                policy.getApiKeyId(),
                policy.getName(),
                policy.getType(),
                policy.getConfig(),
                policy.getPriority(),
                policy.getEnabled(),
                policy.getCreatedAt()
        );
    }
}
