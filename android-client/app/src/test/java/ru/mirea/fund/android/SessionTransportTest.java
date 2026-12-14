package ru.mirea.fund.android;

import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.Test;
import ru.mirea.fund.android.net.ApiFailure;
import ru.mirea.fund.android.net.FundClient;
import ru.mirea.fund.android.security.Sessions;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class SessionTransportTest {
    private static final String USER = """
            {"id":"test-user","email":"demo@example.test","name":"Demo","roles":["VIEWER"],"active":true}
            """;
    private static final String INITIAL = tokens("access-fixture-initial", "refresh-fixture-initial");
    private static final String UPDATED = tokens("access-fixture-rotated", "refresh-fixture-rotated");

    @Test public void nativeLoginThenConcurrentUnauthorizedRequestsRotateOnce() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            AtomicInteger refreshes = new AtomicInteger();
            AtomicInteger protectedCalls = new AtomicInteger();
            CountDownLatch staleRequests = new CountDownLatch(2);
            server.setDispatcher(new Dispatcher() {
                @Override public MockResponse dispatch(RecordedRequest request) throws InterruptedException {
                    assertNotNull(UUID.fromString(request.getHeader("X-Correlation-ID")));
                    if ("/api/auth/login".equals(request.getPath())) {
                        assertTrue(request.getBody().readUtf8().contains("\"clientType\":\"NATIVE\""));
                        return json(200, INITIAL);
                    }
                    if ("/api/auth/refresh".equals(request.getPath())) {
                        refreshes.incrementAndGet();
                        assertNull(request.getHeader("Authorization"));
                        assertTrue(request.getBody().readUtf8().contains("refresh-fixture-initial"));
                        return json(200, UPDATED);
                    }
                    protectedCalls.incrementAndGet();
                    if ("Bearer access-fixture-initial".equals(request.getHeader("Authorization"))) {
                        staleRequests.countDown();
                        if (!staleRequests.await(3, TimeUnit.SECONDS)) return json(500, "{}");
                        return json(401, "{}");
                    }
                    assertEquals("Bearer access-fixture-rotated", request.getHeader("Authorization"));
                    return json(200, USER);
                }
            });
            MemoryStorage storage = new MemoryStorage();
            FundClient client = new FundClient(server.url("/api/").toString(), new Sessions(storage));
            client.login("demo@example.test", "FakePassword123!");
            ExecutorService threads = Executors.newFixedThreadPool(2);
            try {
                var first = threads.submit(() -> client.call(client.api.currentUser()));
                var second = threads.submit(() -> client.call(client.api.currentUser()));
                assertEquals("test-user", first.get(8, TimeUnit.SECONDS).id);
                assertEquals("test-user", second.get(8, TimeUnit.SECONDS).id);
            } finally {
                threads.shutdownNow();
            }
            assertEquals(1, refreshes.get());
            assertEquals(4, protectedCalls.get());
            assertEquals("refresh-fixture-rotated", storage.value);
        }
    }

    @Test public void failedRestoreClearsPersistedSession() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(json(401, "{\"message\":\"Refresh expired\"}"));
            MemoryStorage storage = new MemoryStorage();
            storage.value = "fake-expired-refresh";
            FundClient client = new FundClient(server.url("/api/").toString(), new Sessions(storage));
            assertThrows(ApiFailure.class, client::restore);
            assertNull(client.sessions.user());
            assertNull(storage.value);
        }
    }

    private static String tokens(String access, String refresh) {
        return "{\"accessToken\":\"" + access + "\",\"refreshToken\":\"" + refresh + "\",\"user\":" + USER + "}";
    }

    private static MockResponse json(int status, String body) {
        return new MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body);
    }

    private static final class MemoryStorage implements Sessions.RefreshStorage {
        String value;

        @Override public String read() { return value; }
        @Override public void write(String token) { value = token; }
        @Override public void clear() { value = null; }
    }
}
