package com.community.lostfound;

import com.community.lostfound.dto.ApproveMatchRequest;
import com.community.lostfound.entity.AppUser;
import com.community.lostfound.entity.ApprovedMatch;
import com.community.lostfound.entity.FoundItem;
import com.community.lostfound.entity.LostReport;
import com.community.lostfound.repository.ApprovedMatchRepository;
import com.community.lostfound.repository.FoundItemRepository;
import com.community.lostfound.repository.LostReportRepository;
import com.community.lostfound.service.MatchService;
import com.community.lostfound.webhook.PickupReadyEvent;
import com.community.lostfound.webhook.PickupWebhookListener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.event.TransactionalEventListenerFactory;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Flow;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PickupWebhookTest {
    private static final String URL = "https://receiver.example.test/pickup";
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = mock(HttpClient.class);
    private final PickupReadyEvent event = new PickupReadyEvent(
            5L, 7L, LostReport.Status.READY_FOR_PICKUP, Instant.parse("2026-01-01T12:00:00Z"),
            "resident@example.test", "Sam", "Keys");

    private PickupWebhookListener listener(String url, String token) {
        var listener = new PickupWebhookListener(url, token, mapper);
        ReflectionTestUtils.setField(listener, "client", client);
        return listener;
    }

    @Test
    void skipsUnsafeOrIncompleteDelivery() {
        for (String url : List.of(" ", "invalid", "http://receiver.example.test", "https://user@example.test")) {
            listener(url, "test").send(event);
        }
        listener(URL, " ").send(event);
        var ownerless = new PickupReadyEvent(5L, 7L, event.status(), event.timestamp(), null, null, "Keys");
        assertTrue(ownerless.recipientEmails().isEmpty());
        listener(URL, "test").send(ownerless);
        verifyNoInteractions(client);
        assertFalse(event.toString().contains(event.residentEmail()));
        assertFalse(event.toString().contains(event.residentName()));
    }

    @Test
    void defaultsMissingOrBlankNames() {
        for (String name : new String[]{null, "", "  "}) {
            var unnamed = new PickupReadyEvent(5L, 7L, event.status(), event.timestamp(),
                    event.residentEmail(), name, "Keys");
            assertEquals("Resident", unnamed.residentName());
        }
    }

    @Test
    void transportFailureDoesNotEscape() throws Exception {
        when(client.send(any(), any())).thenThrow(new IOException());
        assertDoesNotThrow(() -> listener(URL, "test").send(event));
    }

    @Test
    void approvalPublishesTheSavedMatchAndOwner() {
        var reports = mock(LostReportRepository.class);
        var items = mock(FoundItemRepository.class);
        var matches = mock(ApprovedMatchRepository.class);
        var events = mock(org.springframework.context.ApplicationEventPublisher.class);
        var service = new MatchService(reports, items, matches, events);
        var date = LocalDate.of(2026, 1, 1);
        var owner = new AppUser("Test", event.residentEmail(), "unused", AppUser.Role.RESIDENT);
        var report = new LostReport("Keys", "Lobby", date, "detail", owner);
        var item = new FoundItem("Keys", "Lobby", date, "description");
        ReflectionTestUtils.setField(report, "id", 7L);
        ReflectionTestUtils.setField(item, "id", 9L);
        when(reports.findForUpdateById(7L)).thenReturn(Optional.of(report));
        when(items.findForUpdateById(9L)).thenReturn(Optional.of(item));
        when(items.findMatchCandidates(9L, FoundItem.Status.AVAILABLE, "Keys", "Lobby", date, date.plusDays(7)))
                .thenReturn(List.of(item));
        when(matches.saveAndFlush(any(ApprovedMatch.class))).thenAnswer(call -> {
            ApprovedMatch saved = call.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 5L);
            return saved;
        });

        var approved = service.approveMatch(7L, new ApproveMatchRequest(9L, true));
        verify(events).publishEvent(new PickupReadyEvent(5L, 7L, LostReport.Status.READY_FOR_PICKUP,
                approved.approvedAt(), owner.getEmail(), owner.getName(), report.getCategory()));
    }

    @ParameterizedTest
    @ValueSource(ints = {204, 503})
    void sendsOnlyAfterCommitAndToleratesReceiverFailure(int statusCode) throws Exception {
        var response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(statusCode);
        when(response.body()).thenReturn(InputStream.nullInputStream());
        doReturn(response).when(client).send(any(), any());

        try (var context = new AnnotationConfigApplicationContext()) {
            context.register(TransactionalEventListenerFactory.class);
            context.getEnvironment().getPropertySources().addFirst(new SystemEnvironmentPropertySource(
                    "testEnvironment", Map.of("MAPLE_PICKUP_WEBHOOK_URL", URL, "MAPLE_PICKUP_WEBHOOK_TOKEN", "test")));
            context.registerBean(ObjectMapper.class, () -> mapper);
            context.scan("com.community.lostfound.webhook");
            context.refresh();
            ReflectionTestUtils.setField(context.getBean(PickupWebhookListener.class), "client", client);

            var source = mock(DataSource.class);
            var connection = mock(Connection.class);
            when(source.getConnection()).thenReturn(connection);
            var tx = new TransactionTemplate(new DataSourceTransactionManager(source));
            tx.executeWithoutResult(status -> {
                context.publishEvent(event);
                status.setRollbackOnly();
            });
            verifyNoInteractions(client);

            tx.executeWithoutResult(status -> {
                context.publishEvent(event);
                verifyNoInteractions(client);
            });
            verify(connection).commit();
            var captor = ArgumentCaptor.forClass(HttpRequest.class);
            verify(client).send(captor.capture(), any());
            var request = captor.getValue();
            assertEquals(URL, request.uri().toString());
            assertEquals("POST", request.method());
            assertEquals("Bearer test", request.headers().firstValue("Authorization").orElseThrow());
            assertEquals("application/json", request.headers().firstValue("Content-Type").orElseThrow());
            assertEquals(mapper.readTree("""
                    {"matchId":5,"lostReportId":7,"status":"READY_FOR_PICKUP","timestamp":"2026-01-01T12:00:00Z",
                     "eventType":"PICKUP_READY","residentEmail":"resident@example.test",
                     "residentName":"Sam","itemCategory":"Keys","recipientEmails":["resident@example.test"]}
                    """), mapper.readTree(requestBody(request)));
        }
    }

    private byte[] requestBody(HttpRequest request) {
        var body = HttpResponse.BodySubscribers.ofByteArray();
        request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<java.nio.ByteBuffer>() {
            public void onSubscribe(Flow.Subscription subscription) { body.onSubscribe(subscription); }
            public void onNext(java.nio.ByteBuffer bytes) { body.onNext(List.of(bytes)); }
            public void onError(Throwable error) { body.onError(error); }
            public void onComplete() { body.onComplete(); }
        });
        return body.getBody().toCompletableFuture().join();
    }
}

