package tw.nekomimi.nekogram.nebula;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;

import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okhttp3.MediaType;
import okio.Buffer;

import static org.junit.Assert.*;

public class CheatbotHashTest {
    private static final String SHA = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test public void completeOriginalBytesOnly() throws Exception {
        var stream = new ByteArrayInputStream(new byte[]{97, 98, 99});
        assertEquals(SHA, CheatbotHash.sha256(stream, 3));
        stream.reset();
        assertNull(CheatbotHash.sha256(stream, 4));
        stream.reset();
        assertNull(CheatbotHash.sha256(stream, 2));
    }

    // Golden values from Pillow L + Lanczos and scipy.fftpack.dct on both axes.
    private String pattern(int width, int height) {
        return CheatbotHash.phash(width, height, (row, y) -> {
            for (int x = 0; x < width; x++) {
                row[x] = ((x * 17 + y * 11) % 256 << 16) | ((x * x + y * 3) % 256 << 8)
                        | ((x * 11 + y * y) % 256);
            }
        });
    }

    @Test public void pillowCompatibility() {
        assertEquals("d55454aa51ae53d3", pattern(137, 93));
        assertEquals("aa712a6b2a3d2a5d", pattern(631, 377));
        assertEquals("92051b72d6b46dab", pattern(19, 21));
    }

    @Test public void usesOnlyRequestedIdsAndTheirFingerprints() throws Exception {
        var client = new CheatbotClient(new OkHttpClient.Builder().addInterceptor(chain -> {
            var request = chain.request();
            Buffer bytes = new Buffer();
            request.body().writeTo(bytes);
            assertEquals("{\"ids\":[\"AgADAQAH\",\"AgAKgA\"],\"hints\":{"
                    + "\"AgADAQAH\":{\"sha256\":\"" + SHA + "\",\"phash\":\"d55454aa51ae53d3\"},"
                    + "\"AgAKgA\":{\"video\":true,\"frame_hashes\":[\"aa712a6b2a3d2a5d\"]}}}", bytes.readUtf8());
            return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("ok")
                    .body(ResponseBody.create("{\"ok\":true,\"matches\":{\"AgAKgA\":\"Rin\"}}",
                            MediaType.get("application/json"))).build();
        }).build());
        var fields = Map.of(1L, new CheatbotClient.Hints(false, SHA, "d55454aa51ae53d3", List.of()),
                Long.MIN_VALUE, new CheatbotClient.Hints(true, null, null, List.of("aa712a6b2a3d2a5d")),
                45L, new CheatbotClient.Hints(false, SHA, null, List.of()));
        assertEquals(Map.of(Long.MIN_VALUE, "Rin"), client.lookup(List.of(1L, Long.MIN_VALUE), fields));
    }
}
