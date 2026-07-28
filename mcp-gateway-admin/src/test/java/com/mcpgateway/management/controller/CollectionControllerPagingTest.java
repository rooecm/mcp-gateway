package com.mcpgateway.management.controller;

import com.mcpgateway.common.api.PageResult;
import com.mcpgateway.management.dto.CollectionDto;
import com.mcpgateway.management.service.CollectionManagementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;

/**
 * 分页接口契约测试：验证响应结构
 * {code, msg, data: {records, current, size, total}}。
 */
class CollectionControllerPagingTest {

    private CollectionManagementService collectionManagementService;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        collectionManagementService = Mockito.mock(CollectionManagementService.class);
        client = WebTestClient
                .bindToController(new CollectionController(collectionManagementService))
                .build();
    }

    @Test
    void pageReturnsSoybeanPaginationEnvelope() {
        CollectionDto record = new CollectionDto(
                1L, "demo", "demo collection", "demo-ns", "ACTIVE",
                LocalDateTime.now(), null);
        Mockito.when(collectionManagementService.listPage(
                        eq(2L), eq(5L), eq("demo"), any(), any()))
                .thenReturn(Mono.just(new PageResult<>(List.of(record), 2L, 5L, 11L)));

        client.get().uri("/manage/collections?current=2&size=5&name=demo")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("0000")
                .jsonPath("$.msg").isNotEmpty()
                .jsonPath("$.data.records[0].id").isEqualTo(1)
                .jsonPath("$.data.records[0].name").isEqualTo("demo")
                .jsonPath("$.data.current").isEqualTo(2)
                .jsonPath("$.data.size").isEqualTo(5)
                .jsonPath("$.data.total").isEqualTo(11);
    }

    @Test
    void pageDefaultsToCurrent1Size10() {
        Mockito.when(collectionManagementService.listPage(
                        anyLong(), anyLong(), any(), any(), any()))
                .thenReturn(Mono.just(new PageResult<>(List.of(), 1L, 10L, 0L)));

        client.get().uri("/manage/collections")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("0000")
                .jsonPath("$.data.records").isEmpty()
                .jsonPath("$.data.current").isEqualTo(1)
                .jsonPath("$.data.size").isEqualTo(10)
                .jsonPath("$.data.total").isEqualTo(0);

        Mockito.verify(collectionManagementService)
                .listPage(1L, 10L, null, null, null);
    }
}
