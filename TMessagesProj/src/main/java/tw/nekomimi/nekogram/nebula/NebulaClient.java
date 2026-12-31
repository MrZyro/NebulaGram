package tw.nekomimi.nekogram.nebula;

import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.EventListener;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** Only invoked on a worker after a user-initiated search. No redirects or implicit retries. */
final class NebulaClient {
    static final int MAX_BYTES = 10 * 1024 * 1024;
    private static final String BASE = "https://api.aoinetwork.in";
    private final OkHttpClient client;
    private final Delay delay;

    enum Stage { UPLOADING, SEARCHING, RETRYING }

    interface Progress {
        void update(Stage stage);
    }

    interface Delay {
        void waitForRetry() throws InterruptedException;
    }

    NebulaClient() {
        this(new OkHttpClient(), () -> Thread.sleep(3000));
    }

    NebulaClient(OkHttpClient base, Delay delay) {
        this.delay = delay;
        client = base.newBuilder()
                .eventListener(new EventListener() {
                    @Override public void requestBodyEnd(Call call, long byteCount) {
                        Progress progress = call.request().tag(Progress.class);
                        if (progress != null) progress.update(Stage.SEARCHING);
                    }
                })
                .callTimeout(35, TimeUnit.SECONDS)
                .readTimeout(35, TimeUnit.SECONDS)
                .writeTimeout(35, TimeUnit.SECONDS)
                .followRedirects(false)
                .retryOnConnectionFailure(false)
                .build();
    }

    private static String read(Response response) throws IOException {
        var source = response.body().source();
        if (source.request(512 * 1024 + 1)) throw new IOException("Response too large");
        return source.readUtf8();
    }

    private boolean ready() throws IOException {
        var call = client.newCall(new Request.Builder().url(BASE + "/health").get().build());
        call.timeout().timeout(5, TimeUnit.SECONDS);
        try (Response response = call.execute()) {
            return response.code() == 200 && NebulaResult.ok(JsonParser.parseString(read(response)).getAsJsonObject());
        }
    }

    NebulaResult identify(byte[] jpeg) throws IOException, InterruptedException {
        return identify(jpeg, stage -> {});
    }

    NebulaResult identify(byte[] jpeg, Progress progress) throws IOException, InterruptedException {
        if (jpeg.length == 0 || jpeg.length > MAX_BYTES) throw new IOException("Invalid image size");
        RequestBody body = new MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("image", "photo.jpg", RequestBody.create(jpeg, MediaType.get("image/jpeg")))
                .build();
        Request request = new Request.Builder().url(BASE + "/api/v1/identify").post(body)
                .tag(Progress.class, progress).build();
        for (int attempt = 0; attempt < 2; attempt++) {
            progress.update(Stage.UPLOADING);
            int code;
            try (Response response = client.newCall(request).execute()) {
                code = response.code();
                if (code == 200) return NebulaResult.parse(read(response));
            }
            if (attempt != 0 || (code != 429 && code != 503)) break;
            progress.update(Stage.RETRYING);
            delay.waitForRetry();
            if (code == 503 && !ready()) break;
        }
        throw new IOException("Nebula unavailable");
    }
}
