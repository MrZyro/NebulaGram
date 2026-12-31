package tw.nekomimi.nekogram.nebula;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.util.List;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

final class NebulaResultLayout {
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private StaticLayout layout;

    private float left, top;
    private boolean drawn;

    record Target(int start, int end, String name) {}
    record Content(String text, List<Target> targets) {}

    static void append(StringBuilder text, List<Target> targets, NebulaCache.Key key, int position) {
        if (key == null) return;
        NebulaResult result = NebulaController.result(key);
        int notice = NebulaController.notice(key, result);
        if (notice == 0 && result == null) {
            String name = CheatbotLookup.name(key);
            if (name == null) return;
            if (text.length() > 0) text.append('\n');
            int start = text.length();
            if (position > 0) text.append(LocaleController.formatString(key.video() ? R.string.CheatbotVideo : R.string.CheatbotPhoto, position)).append(" · ");
            text.append(name).append(" · ").append(getString(R.string.CheatbotSource));
            targets.add(new Target(start, text.length(), name));
            return;
        }
        if (notice == 0 && result.entries.isEmpty()) return;
        if (text.length() > 0) text.append('\n');
        int start = text.length();
        text.append(position > 0 ? LocaleController.formatString(R.string.NebulaPhoto, position) : "Nebula");
        text.append(" · ");
        if (notice != 0) {
            text.append(getString(notice));
            return;
        }
        if ("not_sure".equals(result.status)) text.append(getString(R.string.NebulaNotSure)).append('\n');
        for (int i = 0; i < result.entries.size(); i++) {
            var entry = result.entries.get(i);
            if (i > 0) text.append('\n');
            if (i > 0 || "not_sure".equals(result.status)) start = text.length();
            if (entry.index() > 0) text.append(entry.index()).append(". ");
            if ("unknown".equals(entry.status())) {
                text.append(getString(R.string.NebulaUnknown));
                continue;
            }
            if ("possible".equals(entry.status())) text.append(getString(R.string.NebulaPossible)).append(" · ");
            text.append(entry.label());
            if (!entry.anime().isEmpty()) text.append(" — ").append(entry.anime());
            String name = entry.name().isEmpty() ? entry.shortName() : entry.name();
            targets.add(new Target(start, text.length(), name));
        }
    }

    void reset() {
        layout = null;
        drawn = false;
    }

    Target hit(List<Target> targets, float x, float y) {
        if (!drawn || layout == null) return null;
        x -= left;
        y -= top;
        if (y < 0 || y >= layout.getHeight()) return null;
        int line = layout.getLineForVertical((int) y);
        if (x < layout.getLineLeft(line) || x > layout.getLineRight(line)) return null;
        int offset = layout.getLineStart(line);
        for (Target target : targets) {
            if (offset >= target.start() && offset < target.end()) return target;
        }
        return null;
    }

    int measure(String text, int width) {
        reset();
        if (text.isEmpty() || width <= 0) return 0;
        paint.setTextSize(dp(13));
        layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build();
        return layout.getHeight() + dp(10);
    }

    void draw(Canvas canvas, float x, float y, int color, float alpha) {
        if (layout == null) return;
        paint.setColor(color);
        paint.setAlpha((int) (255 * alpha));
        canvas.save();
        left = x;
        top = y + dp(5);
        drawn = alpha > 0;
        canvas.translate(left, top);
        layout.draw(canvas);
        canvas.restore();
    }
}
