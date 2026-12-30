package tw.nekomimi.nekogram.nebula;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

final class NebulaResultLayout {
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private StaticLayout layout;

    static void append(StringBuilder text, NebulaCache.Key key, int position) {
        if (key == null) return;
        NebulaResult result = NebulaController.result(key);
        int notice = NebulaController.notice(key, result);
        if (notice == 0 && (result == null || result.entries.isEmpty())) return;
        if (text.length() > 0) text.append('\n');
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
            if (entry.index() > 0) text.append(entry.index()).append(". ");
            if ("unknown".equals(entry.status())) {
                text.append(getString(R.string.NebulaUnknown));
                continue;
            }
            if ("possible".equals(entry.status())) text.append(getString(R.string.NebulaPossible)).append(" · ");
            text.append(entry.label());
            if (!entry.anime().isEmpty()) text.append(" — ").append(entry.anime());
        }
    }

    int measure(String text, int width) {
        layout = null;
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
        canvas.translate(x, y + dp(5));
        layout.draw(canvas);
        canvas.restore();
    }
}
