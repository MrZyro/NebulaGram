package tw.nekomimi.nekogram.nebula;

import android.os.SystemClock;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.UserConfig;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.nebula.NebulaCache.Key;

/** UI-thread queue. A delayed response can only update the entry that requested it. */
final class CheatbotLookup {
    private static final class Worker {
        static final CheatbotClient client = new CheatbotClient(new OkHttpClient());
    }

    static final class Entry {
        String name;
        boolean ready, recheck;
        volatile boolean cancelled;
        boolean hashed;
        long until = Long.MAX_VALUE;
    }

    private static final Map<Key, Entry> cache = new LinkedHashMap<>();
    private static final Map<Key, Entry> queue = new LinkedHashMap<>();
    private static final java.util.concurrent.ExecutorService worker = Executors.newSingleThreadExecutor();
    private static boolean scheduled;
    private static long cooldown;

    static boolean enabled() {
        return NekoConfig.nebulaButton && NekoConfig.cheatbotLookup;
    }

    static String name(Key key) {
        Entry entry = cache.get(key);
        return entry == null || !enabled() ? null : entry.name;
    }

    static void visible(Key key, boolean ready) {
        long now = SystemClock.elapsedRealtime();
        Entry old = cache.get(key);
        if (!enabled() || now < cooldown) return;
        if (old != null && now < old.until) {
            if (old.ready || !ready || old.name != null) return;
            // The download finished during an ID-only lookup. Recheck just once on a miss.
            if (old.until == Long.MAX_VALUE) {
                old.recheck = true;
                return;
            }
            if (old.hashed) return;
        }
        Entry entry = new Entry();
        entry.ready = ready;
        cache.put(key, entry);
        queue.put(key, entry);
        if (cache.size() > 512) cache.remove(cache.keySet().iterator().next());
        if (queue.size() > 48) {
            Key oldest = queue.keySet().iterator().next();
            cache.remove(oldest, queue.remove(oldest));
        }
        if (!scheduled) {
            scheduled = true;
            AndroidUtilities.runOnUIThread(CheatbotLookup::send, 100);
        }
    }

    private static void send() {
        Map<Key, Entry> batch = new LinkedHashMap<>();
        Map<Key, CheatbotMedia> sources = new LinkedHashMap<>();
        var iterator = queue.entrySet().iterator();
        while (iterator.hasNext() && batch.size() < CheatbotClient.MAX_BATCH) {
            var item = iterator.next();
            Key key = item.getKey();
            Entry entry = item.getValue();
            if (!batch.isEmpty()) {
                var first = batch.keySet().iterator().next();
                if (first.account() != key.account() || first.video() != key.video()) continue;
            }
            iterator.remove();
            var source = NebulaController.visibleMedia(key);
            if (cache.get(key) == entry && enabled() && source != null
                    && UserConfig.getInstance(key.account()).getClientUserId() == key.user()) {
                batch.put(key, entry);
                sources.put(key, source);
                if (key.video() && batch.size() == 2) break;
            } else {
                cache.remove(key, entry);
            }
        }
        if (batch.isEmpty()) {
            scheduled = false;
            return;
        }
        worker.execute(() -> {
            Map<Long, String> matches = null;
            try {
                var ids = new ArrayList<Long>();
                var hints = new LinkedHashMap<Long, CheatbotClient.Hints>();
                for (var item : batch.entrySet()) {
                    Key key = item.getKey();
                    Entry entry = item.getValue();
                    if (entry.cancelled) continue;
                    var info = sources.get(key).read();
                    entry.hashed = info.hashed();
                    hints.put(key.photo(), info);
                }
                for (var item : batch.entrySet()) {
                    Key key = item.getKey();
                    if (!item.getValue().cancelled && UserConfig.getInstance(key.account()).getClientUserId() == key.user()) {
                        ids.add(key.photo());
                    }
                }
                matches = ids.isEmpty() ? java.util.Collections.emptyMap() : Worker.client.lookup(ids, hints);
            } catch (Exception | OutOfMemoryError unavailable) {
                // Auto lookup is best effort. Never upload an image or start a model search here.
            }
            var answer = matches;
            AndroidUtilities.runOnUIThread(() -> complete(batch, answer));
        });
    }

    static void complete(Map<Key, Entry> batch, Map<Long, String> matches) {
        long now = SystemClock.elapsedRealtime();
        for (var item : batch.entrySet()) {
            Key key = item.getKey();
            Entry entry = item.getValue();
            if (cache.get(key) != entry) continue;
            if (matches == null || !enabled() || UserConfig.getInstance(key.account()).getClientUserId() != key.user()) {
                cache.remove(key);
                if (matches == null) cooldown = now + 30000;
                continue;
            }
            entry.name = matches.get(key.photo());
            entry.until = now + (entry.name == null ? 300000 : 3600000);
            if (entry.name != null) NebulaController.changed(key);
            else if (!entry.hashed && entry.recheck) visible(key, true);
        }
        if (now < cooldown) {
            queue.forEach((key, entry) -> cache.remove(key, entry));
            queue.clear();
        }
        send();
    }

    static void invalidateMiss(int account, String id) {
        for (var entry : new ArrayList<>(cache.entrySet())) {
            var key = entry.getKey();
            if (key.account() == account && entry.getValue().name == null && CheatbotClient.uniqueId(key.photo()).equals(id)) {
                dismiss(key);
                if (NebulaController.visibleMedia(key) != null) NebulaController.mediaVisible(key, true);
            }
        }
    }

    static void dismiss(Key key) {
        queue.remove(key);
        Entry entry = cache.remove(key);
        if (entry != null) entry.cancelled = true;
    }

    static void clear(int account) {
        queue.keySet().removeIf(key -> account < 0 || key.account() == account);
        cache.entrySet().removeIf(item -> {
            if (account >= 0 && item.getKey().account() != account) return false;
            item.getValue().cancelled = true;
            return true;
        });
        cooldown = 0;
    }
}
