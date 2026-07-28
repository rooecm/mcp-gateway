package com.mcpgateway.management.service;

import com.mcpgateway.common.api.PageResult;
import com.mcpgateway.common.exception.ResourceNotFoundException;
import com.mcpgateway.entity.SecurityPolicyEntity;
import com.mcpgateway.management.dto.PolicyCreateRequestDto;
import com.mcpgateway.management.dto.PolicyDto;
import com.mcpgateway.repository.SecurityPolicyRepository;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class PolicyManagementService {

    private final SecurityPolicyRepository securityPolicyRepository;

    public PolicyManagementService(SecurityPolicyRepository securityPolicyRepository) {
        this.securityPolicyRepository = securityPolicyRepository;
    }

    public Flux<PolicyDto> listAll() {
        return securityPolicyRepository.findAll().map(this::toDto);
    }

    /**
     * 分页查询安全策略列表，搜索条件均为可选。
     *
     * @param current 页码（从 1 开始）
     * @param size    页大小
     * @param name    策略名模糊匹配，可选
     * @param type    类型精确匹配，可选
     * @param enabled 启用状态精确匹配，可选
     * @return 分页结果
     */
    public Mono<PageResult<PolicyDto>> listPage(long current, long size,
                                                String name, String type, Boolean enabled) {
        long safeCurrent = PageQuerySupport.sanitizeCurrent(current);
        long safeSize = PageQuerySupport.sanitizeSize(size);
        String nameFilter = PageQuerySupport.normalize(name);
        String typeFilter = PageQuerySupport.normalize(type);

        Mono<List<PolicyDto>> recordsMono = securityPolicyRepository
                .findPage(nameFilter, typeFilter, enabled,
                        safeSize, PageQuerySupport.offset(safeCurrent, safeSize))
                .map(this::toDto)
                .collectList();
        Mono<Long> totalMono = securityPolicyRepository.countByFilters(nameFilter, typeFilter, enabled);
        return Mono.zip(recordsMono, totalMono)
                .map(tuple -> new PageResult<>(tuple.getT1(), safeCurrent, safeSize, tuple.getT2()));
    }

    public Mono<PolicyDto> create(PolicyCreateRequestDto request) {
        SecurityPolicyEntity policy = new SecurityPolicyEntity();
        policy.setApiKeyId(request.apiKeyId());
        policy.setName(request.name());
        policy.setType(request.type());
        policy.setConfig(request.config());
        policy.setPriority(request.priority() != null ? request.priority() : 100);
        policy.setEnabled(!Boolean.FALSE.equals(request.enabled()));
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
                    // priority/enabled 在 DB 为 NOT NULL，UPDATE 语句会写入所有列，
                    // 请求未携带时保留既有值，避免写入 NULL 触发约束报错
                    policy.setPriority(request.priority() != null ? request.priority() : policy.getPriority());
                    policy.setEnabled(request.enabled() != null ? request.enabled() : policy.getEnabled());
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
