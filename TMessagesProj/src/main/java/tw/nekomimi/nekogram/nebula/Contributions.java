package tw.nekomimi.nekogram.nebula;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicIntegerArray;

/** Account-scoped outbox. Only extracted character fields are persisted. */
public final class Contributions {
    private static final int ACCOUNTS = UserConfig.MAX_ACCOUNT_COUNT;
    private static final AtomicIntegerArray generations = new AtomicIntegerArray(ACCOUNTS);
    private static final ScheduledThreadPoolExecutor worker = new ScheduledThreadPoolExecutor(1);
    private static final ContributionClient client = new ContributionClient(NebulaClient.BASE);
    private static boolean registered;
    private static volatile boolean foreground;
    private static CaptionRules rules;
    private static long checked;
    private static boolean pending;
    private static int backoff = 5;
    private static final LinkedHashMap<String, String> seen = new LinkedHashMap<>();
    private static final LinkedHashMap<String, Candidate> waiting = new LinkedHashMap<>();
    private static final NotificationCenter.NotificationCenterDelegate listener = Contributions::received;

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("nebula_collection", Context.MODE_PRIVATE);
    }

    public static boolean informed() { return prefs().contains("contribute"); }
    public static boolean enabled() { return prefs().getBoolean("contribute", true); }
    public static boolean personal(int account) {
        return prefs().getLong("private" + account, -1) == UserConfig.getInstance(account).getClientUserId();
    }

    public static void setEnabled(boolean value) {
        prefs().edit().putBoolean("contribute", value).apply();
        if (!value) {
            for (int i = 0; i < ACCOUNTS; i++) logout(i);
        } else {
            worker.execute(Contributions::refresh);
        }
    }

    public static void setPersonal(int account, boolean value) {
        if (value) prefs().edit().putLong("private" + account, UserConfig.getInstance(account).getClientUserId()).apply();
        else logout(account);
    }

    public static synchronized void logout(int account) {
        generations.incrementAndGet(account);
        client.cancel();
        prefs().edit().remove("private" + account).remove("queue" + account).remove("owner" + account).apply();
        worker.execute(() -> {
            waiting.entrySet().removeIf(e -> e.getValue().account == account);
            seen.keySet().removeIf(k -> k.startsWith(account + ":"));
        });
    }

    public static void foreground(boolean active) {
        foreground = active;
        if (!active) return;
        if (!registered) {
            registered = true;
            for (int i = 0; i < ACCOUNTS; i++) {
                var center = NotificationCenter.getInstance(i);
                center.addObserver(listener, NotificationCenter.messagesDidLoad);
                center.addObserver(listener, NotificationCenter.didReceiveNewMessages);
                center.addObserver(listener, NotificationCenter.replaceMessagesObjects);
                center.addObserver(listener, NotificationCenter.fileLoaded);
            }
            worker.scheduleWithFixedDelay(() -> {
                if (foreground) refresh();
            }, 60, 60, TimeUnit.SECONDS);
        }
        worker.execute(Contributions::refresh);
    }

    private static void refresh() {
        if (!informed() || !enabled()) return;
        if (rules == null) {
            try { rules = new CaptionRules(prefs().getString("patterns", "")); }
            catch (RuntimeException absent) { /* First run or invalid cache. */ }
        }
        long now = SystemClock.elapsedRealtime();
        if (checked == 0 || now - checked >= 59000) {
            checked = now;
            try {
                String json = client.fetch(rules == null ? null : rules.version);
                if (json != null) {
                    rules = new CaptionRules(json);
                    prefs().edit().putString("patterns", json).apply();
                }
            } catch (Exception offline) { /* Continue using the last complete snapshot. */ }
        }
        schedule(0);
    }

    private static void received(int event, int account, Object... args) {
        if (!informed() || !enabled() || account < 0 || account >= ACCOUNTS || worker.getQueue().size() > 256) return;
        if (event == NotificationCenter.fileLoaded) {
            if (args.length > 0 && args[0] instanceof String file) worker.execute(() -> {
                Candidate candidate = waiting.remove(account + ":" + file);
                if (candidate != null && candidate.current()) candidate.store();
            });
            return;
        }
        int index = event == NotificationCenter.messagesDidLoad ? 2 : 1;
        if (args.length <= index || !(args[index] instanceof List<?> messages)) return;
        long owner = UserConfig.getInstance(account).getClientUserId();
        if (owner == 0) return;
        var items = new ArrayList<Incoming>();
        for (var value : messages) {
            if (!(value instanceof MessageObject m) || m.currentAccount != account) continue;
            var raw = m.messageOwner;
            if (raw == null || raw.message == null || raw.message.isEmpty() || raw.message.length() > 4096
                    || raw.id <= 0 || raw.noforwards || raw.ttl != 0 || raw.ttl_period != 0 || raw.destroyTime != 0
                    || m.scheduled || !m.isSent() || m.isSponsored() || m.isSecret() || m.isSecretMedia()
                    || m.isPaid() || m.isEphemeral() || m.isLivePhoto() || m.preview || m.previewForward || m.sendPreview
                    || m.isRepostPreview || m.useCustomPhoto || m.isHiddenSensitive() || m.hasRevealedExtendedMedia()
                    || m.hasMediaSpoilers() && !m.isMediaSpoilersRevealed) continue;
            var media = raw.media;
            if (media == null || media.ttl_seconds != 0) continue;
            long peer = m.getDialogId();
            var controller = MessagesController.getInstance(account);
            if (peer == 0 || peer == owner || DialogObject.isEncryptedDialog(peer) || controller.isPeerNoForwards(peer)) continue;
            String source;
            if (peer > 0) {
                var user = controller.getUser(peer);
                if (user == null || !user.bot && !personal(account)) continue;
                source = user.bot ? "bot" : "personal";
            } else {
                var chat = controller.getChat(-peer);
                if (chat == null || chat.noforwards) continue;
                source = chat.broadcast ? "channel" : "group";
            }
            boolean photo = m.type == MessageObject.TYPE_PHOTO && media instanceof TLRPC.TL_messageMediaPhoto
                    && media.photo != null && media.photo.id != 0;
            boolean video = (m.type == MessageObject.TYPE_VIDEO || m.type == MessageObject.TYPE_GIF)
                    && media instanceof TLRPC.TL_messageMediaDocument && media.document != null
                    && media.document.id != 0 && media.document.key == null;
            if (!photo && !video) continue;
            items.add(new Incoming(account, owner, generations.get(account), raw.message, source,
                    photo ? "image" : m.type == MessageObject.TYPE_GIF ? "gif" : "video",
                    photo ? media.photo.id : media.document.id, new CheatbotMedia(m)));
        }
        if (!items.isEmpty()) worker.execute(() -> {
            if (rules == null) refresh();
            if (rules == null) return;
            for (var item : items) {
                if (!valid(item.account, item.owner, item.generation)) return;
                JsonObject row = rules.extract(item.caption);
                if (row == null) continue;
                String id = CheatbotClient.uniqueId(item.mediaId);
                String key = item.account + ":" + id;
                String name = row.get("name").getAsString();
                if (name.equals(seen.get(key))) continue;
                seen.put(key, name);
                if (seen.size() > 4096) seen.remove(seen.keySet().iterator().next());
                row.addProperty("event_id", UUID.randomUUID().toString());
                row.addProperty("media_type", item.type);
                row.addProperty("file_unique_id", id);
                row.addProperty("source_type", item.source);
                var entry = new Candidate(item.account, item.owner, item.generation, item.media, row);
                entry.store();
            }
        });
    }

    private record Incoming(int account, long owner, int generation, String caption, String source,
                            String type, long mediaId, CheatbotMedia media) {}

    private static boolean valid(int account, long owner, int generation) {
        return enabled() && informed() && generations.get(account) == generation
                && owner != 0 && UserConfig.getInstance(account).getClientUserId() == owner;
    }

    private record Candidate(int account, long owner, int generation, CheatbotMedia media, JsonObject row) {
        boolean current() { return valid(account, owner, generation); }
        void store() {
            if (!current()) return;
            var hints = media.read();
            if (!current()) return;
            if (!hints.hashed()) {
                for (String file : media.metadata(row)) waiting.put(account + ":" + file, this);
                while (waiting.size() > 512) waiting.remove(waiting.keySet().iterator().next());
            } else {
                media.metadata(row);
                hints.json().entrySet().forEach(e -> {
                    if (!e.getKey().equals("video")) row.add(e.getKey(), e.getValue());
                });
            }
            var queue = load(account, owner);
            queue.add(row.deepCopy());
            while (queue.size() > 512) queue.remove(0);
            save(account, owner, generation, queue);
            schedule(1);
        }
    }

    private static JsonArray load(int account, long owner) {
        if (prefs().getLong("owner" + account, 0) == owner) {
            try { return JsonParser.parseString(prefs().getString("queue" + account, "[]")).getAsJsonArray(); }
            catch (RuntimeException corrupt) { /* Ignore an invalid local queue. */ }
        }
        return new JsonArray();
    }

    private static synchronized void save(int account, long owner, int generation, JsonArray queue) {
        if (valid(account, owner, generation)) prefs().edit().putLong("owner" + account, owner)
                .putString("queue" + account, queue.toString()).apply();
    }

    private static void schedule(int seconds) {
        if (pending) return;
        pending = true;
        worker.schedule(Contributions::flush, seconds, TimeUnit.SECONDS);
    }

    private static void flush() {
        pending = false;
        boolean more = false;
        for (int i = 0; i < ACCOUNTS; i++) {
            final int account = i, generation = generations.get(i);
            long owner = UserConfig.getInstance(i).getClientUserId();
            if (!valid(i, owner, generation)) continue;
            var queue = load(i, owner);
            if (queue.size() == 0) continue;
            var batch = new JsonArray();
            while (batch.size() < 12 && queue.size() > 0) batch.add(queue.remove(0));
            try {
                var results = client.send(batch, () -> valid(account, owner, generation));
                if (!valid(i, owner, generation)) continue;
                for (int j = 0; j < batch.size(); j++) {
                    String result = results.get(j).getAsString();
                    if ("retry".equals(result)) queue.add(batch.get(j));
                    else if ("saved".equals(result)) {
                        String id = batch.get(j).getAsJsonObject().get("file_unique_id").getAsString();
                        AndroidUtilities.runOnUIThread(() -> {
                            if (valid(account, owner, generation)) CheatbotLookup.invalidateMiss(account, id);
                        });
                    }
                }
                save(i, owner, generation, queue);
                more |= queue.size() > 0;
                backoff = 5;
            } catch (Exception offline) {
                schedule(backoff);
                backoff = Math.min(300, backoff * 2);
                return;
            }
        }
        if (more) schedule(1);
    }
}
