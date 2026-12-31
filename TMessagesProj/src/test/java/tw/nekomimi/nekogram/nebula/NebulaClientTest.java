package tw.nekomimi.nekogram.nebula;

import org.junit.Test;
import org.telegram.tgnet.TLRPC;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;

import static org.junit.Assert.*;

public class NebulaClientTest {
    private static final String NONE = "{\"ok\":true,\"status\":\"no_match\",\"name\":null,\"score\":null}";
    private static final byte[] IMAGE = { 1, 2, 3 };
    private final List<String> calls = new ArrayList<>();
    private int delays;

    private NebulaClient fake(Integer... codes) {
        var queue = new ArrayDeque<>(Arrays.asList(codes));
        OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
            var request = chain.request();
            assertEquals("api.aoinetwork.in", request.url().host());
            assertTrue(request.url().isHttps());
            assertNull(request.header("Authorization"));
            calls.add(request.method() + " " + request.url().encodedPath());
            boolean upload = "POST".equals(request.method());
            if (upload) {
                assertEquals("/api/v1/identify", request.url().encodedPath());
                assertTrue(request.body().contentType().toString().startsWith("multipart/form-data"));
                Buffer buffer = new Buffer();
                request.body().writeTo(buffer);
                String wire = buffer.readUtf8();
                assertTrue(wire.contains("name=\"image\"; filename=\"photo.jpg\""));
                assertTrue(wire.contains("image/jpeg"));
                assertEquals(2, wire.split("Content-Disposition:").length);
            } else {
                assertEquals("/health", request.url().encodedPath());
                assertNull(request.body());
            }
            int code = queue.remove();
            if (code == -1) throw new SocketTimeoutException();
            return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .code(code).message("mock")
                    .body(ResponseBody.create(upload ? NONE : "{\"ok\":true}", MediaType.get("application/json"))).build();
        }).build();
        return new NebulaClient(http, () -> delays++);
    }

    @Test public void preferDetailedTelegramPhotoOnlyWhenItSavesAtLeastAQuarter() {
        var medium = new TLRPC.TL_photoSize();
        medium.w = 800;
        medium.h = 512;
        medium.size = 750;
        var large = new TLRPC.TL_photoSizeProgressive();
        large.w = 1280;
        large.h = 820;
        large.size = 1000;
        var sizes = Arrays.asList(medium, large);
        assertSame(medium, NebulaImageHelper.preferred(sizes));
        medium.size = 751;
        assertSame(large, NebulaImageHelper.preferred(sizes));
        medium.size = 500;
        medium.h = 450;
        assertSame(large, NebulaImageHelper.preferred(sizes));
        assertNull(NebulaImageHelper.preferred(new ArrayList<>()));
    }

    @Test public void noRequestBeforeTapAndNoPreflight() throws Exception {
        var client = fake(200);
        assertTrue(calls.isEmpty());
        assertEquals("no_match", client.identify(IMAGE).status);
        assertEquals(1, calls.size());
        assertEquals(0, delays);
    }

    @Test public void busyRetriesOnlyOnce() throws Exception {
        List<NebulaClient.Stage> stages = new ArrayList<>();
        assertEquals("no_match", fake(429, 200).identify(IMAGE, stages::add).status);
        assertEquals(Arrays.asList(NebulaClient.Stage.UPLOADING, NebulaClient.Stage.RETRYING,
                NebulaClient.Stage.UPLOADING), stages);
        assertEquals(1, delays);
        assertEquals(2, calls.size());
        assertThrows(IOException.class, () -> fake(429, 429).identify(IMAGE));
        assertEquals(4, calls.size());
    }

    @Test public void loadingChecksReadinessBeforeOneRetry() throws Exception {
        fake(503, 200, 200).identify(IMAGE);
        assertEquals(Arrays.asList("POST /api/v1/identify", "GET /health", "POST /api/v1/identify"), calls);
        assertThrows(IOException.class, () -> fake(503, 503).identify(IMAGE));
        assertEquals(5, calls.size());
    }

    @Test public void errorsAndInvalidSizes() {
        assertThrows(IOException.class, () -> fake().identify(new byte[NebulaClient.MAX_BYTES + 1]));
        assertThrows(IOException.class, () -> fake().identify(new byte[0]));
        assertTrue(calls.isEmpty());
        for (int code : new int[]{400, 413, 415, 422, 504, -1}) {
            assertThrows(IOException.class, () -> fake(code).identify(IMAGE));
        }
        assertEquals(6, calls.size());
        assertEquals(0, delays);
    }

    @Test public void cacheRoundTripAndAlternatives() {
        String person = "\"name\":\"Character\",\"short_name\":\"Char\",\"anime\":\"Series\"";
        String match = "{\"ok\":true,\"status\":\"match\",\"report\":\"<b>ignored</b>\"," + person + "}";
        NebulaResult result = NebulaResult.parse(match);
        assertFalse(result.toCache().contains("report"));
        assertEquals("Character (Char)", NebulaResult.parse(result.toCache()).entries.get(0).label());
        var uncertain = NebulaResult.parse("{\"ok\":true,\"status\":\"not_sure\"," + person
                + ",\"suggestions\":[" + match + "," + match + "," + match + "]}");
        assertEquals(3, NebulaResult.parse(uncertain.toCache()).entries.size());
        assertEquals("no_match", NebulaResult.parse(NebulaResult.parse(NONE).toCache()).status);
    }

    @Test public void facesUseTheirOwnStatusAndLeftToRightOrder() {
        var result = NebulaResult.parse("""
            {"ok":true,"status":"multiple","name":null,"faces":[
            {"index":3,"status":"unknown","name":null},
            {"index":2,"status":"possible","name":"B","anime":"Series"},
            {"index":1,"status":"match","name":"A","anime":"Series"}]}
            """);
        var entries = NebulaResult.parse(result.toCache()).entries;
        assertEquals("A", entries.get(0).name());
        assertEquals("possible", entries.get(1).status());
        assertEquals("unknown", entries.get(2).status());
    }

    @Test public void malformedResponsesCannotBecomeMatches() {
        for (String invalid : new String[]{"bad", "{}", "{\"ok\":false}", "{\"ok\":true,\"status\":\"match\"}",
                "{\"ok\":true,\"status\":\"multiple\",\"faces\":[]}"}) {
            assertThrows(RuntimeException.class, () -> NebulaResult.parse(invalid));
        }
    }
}
