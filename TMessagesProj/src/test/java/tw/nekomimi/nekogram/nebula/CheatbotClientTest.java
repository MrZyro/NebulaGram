package tw.nekomimi.nekogram.nebula;

import org.junit.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;

import static org.junit.Assert.*;

public class CheatbotClientTest {
    private final AtomicInteger calls = new AtomicInteger();

    @Test public void kurigramPhotoIdsIncludeZeroRunsAndSignedLongs() {
        assertEquals("AgADAQAH", CheatbotClient.uniqueId(1));
        assertEquals("AgAD782riWdFIwE", CheatbotClient.uniqueId(81985529216486895L));
        assertEquals("AgAKgA", CheatbotClient.uniqueId(Long.MIN_VALUE));
        assertEquals("AgAD__________8", CheatbotClient.uniqueId(-1));
        assertThrows(IllegalArgumentException.class, () -> CheatbotClient.uniqueId(0));
    }

    private CheatbotClient fake(int code, String json) {
        return new CheatbotClient(new OkHttpClient.Builder().addInterceptor(chain -> {
            var request = chain.request();
            assertEquals(1, calls.incrementAndGet());
            assertEquals("POST", request.method());
            assertEquals("https://api.aoinetwork.in/api/v1/cheatbot/lookup", request.url().toString());
            assertNull(request.header("Authorization"));
            Buffer bytes = new Buffer();
            request.body().writeTo(bytes);
            assertEquals("{\"ids\":[\"AgADAQAH\",\"AgAKgA\"]}", bytes.readUtf8());
            return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .code(code).message("test").body(ResponseBody.create(json, MediaType.get("application/json"))).build();
        }).build());
    }

    @Test public void exactMatchesOnly() throws Exception {
        var client = fake(200, """
                {"ok":true,"matches":{"AgADAQAH":" Kamina ","AgAKgA":null,"extra":"Other"}}
                """);
        assertEquals(Map.of(1L, "Kamina"), client.lookup(List.of(1L, Long.MIN_VALUE)));
    }

    @Test public void missDoesNotTryAnythingElse() throws Exception {
        var client = fake(200, "{\"ok\":true,\"matches\":{}}");
        assertTrue(client.lookup(List.of(1L, Long.MIN_VALUE)).isEmpty());
        assertEquals(1, calls.get());
    }

    @Test public void serviceOfflineDoesNotStartSearchOrRetry() {
        var client = fake(503, "{}");
        assertThrows(IOException.class, () -> client.lookup(List.of(1L, Long.MIN_VALUE)));
        assertEquals(1, calls.get());
    }
}
