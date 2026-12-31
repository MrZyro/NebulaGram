package tw.nekomimi.nekogram.nebula;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;

final class ContributionClient {
    private final String base;
    private final OkHttpClient client = new OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS)
            .followRedirects(false).retryOnConnectionFailure(false).build();
    private volatile Call upload;

    ContributionClient(String origin) {
        base = origin + "/api/v1/cheatbot/";
    }

    String fetch(String version) throws IOException {
        var request = new Request.Builder().url(base + "patterns");
        if (version != null) request.header("If-None-Match", "\"" + version + "\"");
        try (var response = client.newCall(request.build()).execute()) {
            if (response.code() == 304) return null;
            if (response.code() != 200 || response.body().source().request(1048577)) throw new IOException();
            return response.body().source().readUtf8();
        }
    }

    void cancel() {
        var current = upload;
        if (current != null) current.cancel();
    }

    interface Guard { boolean active(); }

    // The server acknowledges individual entries. Never retry an already accepted item
    // with a new event ID, even if the socket closes before the reply arrives.
    JsonArray send(JsonArray batch, Guard guard) throws IOException {
        var body = new JsonObject();
        body.add("items", batch);
        var request = new Request.Builder().url(base + "contributions")
                .post(RequestBody.create(body.toString(), MediaType.get("application/json"))).build();
        Call call = client.newCall(request);
        upload = call;
        try {
            if (!guard.active()) throw new IOException();
            try (var response = call.execute()) {
                if (response.code() != 200 || response.body().source().request(16385)) throw new IOException();
                var results = JsonParser.parseString(response.body().source().readUtf8())
                        .getAsJsonObject().getAsJsonArray("results");
                if (results.size() != batch.size()) throw new IOException();
                return results;
            }
        } finally {
            upload = null;
        }
    }
}
