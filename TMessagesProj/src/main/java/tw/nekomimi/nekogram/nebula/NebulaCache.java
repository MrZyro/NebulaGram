package tw.nekomimi.nekogram.nebula;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.LruCache;

import org.telegram.messenger.ApplicationLoader;

/** Private to this installation. Never store the image, access hash or message text. */
final class NebulaCache {
    record Key(int account, long user, long photo, boolean video) {
        Key(int account, long user, long photo) {
            this(account, user, photo, false);
        }

        String storageKey() {
            return user + "_" + photo;
        }
    }

    private final LruCache<Key, NebulaResult> recent = new LruCache<>(128);

    static SharedPreferences preferences(int account) {
        return ApplicationLoader.applicationContext.getSharedPreferences("nebula_v1_" + account, Context.MODE_PRIVATE);
    }

    NebulaResult get(Key key) {
        NebulaResult result = recent.get(key);
        if (result != null) return result;
        SharedPreferences prefs = preferences(key.account());
        String value = prefs.getString(key.storageKey(), null);
        if (value == null) return null;
        try {
            result = NebulaResult.parse(value);
            recent.put(key, result);
            return result;
        } catch (RuntimeException invalid) {
            prefs.edit().remove(key.storageKey()).apply();
            return null;
        }
    }

    void put(Key key, NebulaResult result) {
        recent.put(key, result);
        preferences(key.account()).edit().putString(key.storageKey(), result.toCache()).apply();
    }

    void clear(int account) {
        recent.evictAll();
        preferences(account).edit().clear().apply();
    }
}
