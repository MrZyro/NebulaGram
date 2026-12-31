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

    static void visible(Key key) {
        long now = SystemClock.elapsedRealtime();
        Entry old = cache.get(key);
        if (!enabled() || now < cooldown || old != null && now < old.until) return;
        Entry entry = new Entry();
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
        var iterator = queue.entrySet().iterator();
        while (iterator.hasNext() && batch.size() < CheatbotClient.MAX_BATCH) {
            var item = iterator.next();
            Key key = item.getKey();
            Entry entry = item.getValue();
            iterator.remove();
            if (cache.get(key) == entry && enabled() && NebulaController.stillVisible(key)
                    && UserConfig.getInstance(key.account()).getClientUserId() == key.user()) {
                batch.put(key, entry);
            } else {
                cache.remove(key, entry);
            }
        }
        if (batch.isEmpty()) {
            scheduled = false;
            return;
        }
        var ids = new ArrayList<Long>();
        for (Key key : batch.keySet()) if (!ids.contains(key.photo())) ids.add(key.photo());
        worker.execute(() -> {
            Map<Long, String> matches = null;
            try {
                matches = Worker.client.lookup(ids);
            } catch (Exception unavailable) {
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
        }
        if (now < cooldown) {
            queue.forEach((key, entry) -> cache.remove(key, entry));
            queue.clear();
        }
        send();
    }

    static void dismiss(Key key) {
        queue.remove(key);
        cache.remove(key);
    }

    static void clear(int account) {
        queue.keySet().removeIf(key -> account < 0 || key.account() == account);
        cache.keySet().removeIf(key -> account < 0 || key.account() == account);
        cooldown = 0;
    }
}
