package tw.nekomimi.nekogram.nebula;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;

import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.nebula.NebulaCache.Key;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

/** One reusable overlay per photo cell. An album shares a footer drawn by its bottom-left cell. */
public final class NebulaOverlay {
    private final Runnable remeasure;
    private final Runnable invalidate;
    private final RectF button = new RectF();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final NebulaResultLayout layout = new NebulaResultLayout();
    private MessageObject message;
    private MessageObject.GroupedMessages group;
    private Key key;
    private String text = "";
    private boolean tracking, pressed;
    private float downX, downY;

    public NebulaOverlay(Runnable remeasure, Runnable invalidate) {
        this.remeasure = remeasure;
        this.invalidate = invalidate;
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    public void bind(MessageObject photo, MessageObject.GroupedMessages album) {
        tracking = pressed = false;
        button.setEmpty();
        message = photo;
        group = album;
        key = NebulaController.key(photo);
        text = content();
        NebulaController.observe(this, true);
    }

    public void detach() {
        NebulaController.observe(this, false);
        message = null;
        group = null;
        key = null;
        text = "";
        button.setEmpty();
        tracking = pressed = false;
    }

    private String content() {
        if (!NekoConfig.nebulaButton) return "";
        StringBuilder lines = new StringBuilder();
        if (group == null) {
            NebulaResultLayout.append(lines, key, 0);
        } else {
            int index = 0;
            for (MessageObject item : group.messages) {
                if (item.type == MessageObject.TYPE_PHOTO) {
                    NebulaResultLayout.append(lines, NebulaController.key(item), ++index);
                }
            }
        }
        return lines.toString();
    }

    void changed(Key changed) {
        if (changed != null && !changed.equals(key) && group == null) return;
        if (changed == null || !text.equals(content())) remeasure.run();
        else invalidate.run();
    }

    public boolean hasResult() {
        return !text.isEmpty();
    }

    public int measure(int width) {
        return layout.measure(text, width);
    }

    public void drawResult(Canvas canvas, float x, float y, int color, float alpha) {
        if (NekoConfig.nebulaButton) layout.draw(canvas, x, y, color, alpha);
    }

    public void drawButton(Canvas canvas, ImageReceiver image, boolean shown) {
        button.setEmpty();
        if (!shown || key == null || !image.getVisible() || !NekoConfig.nebulaButton) return;
        String label = getString(NebulaController.loading(key) ? R.string.NebulaSearching : R.string.NebulaSearch);
        float inset = dp(6);
        float width = image.getImageWidth() - inset * 2;
        float height = Math.min(dp(26), image.getImageHeight() - inset * 2);
        if (width <= 0 || height <= 0) return;
        if (label.isEmpty()) return;
        paint.setTextSize(dp(12));
        float natural = paint.measureText(label) + dp(16);
        float scale = Math.min(1f, Math.min(width / natural, height / dp(26)));
        float left = image.getImageX() + inset;
        float top = image.getImageY() + inset;
        button.set(left, top, left + natural * scale, top + dp(26) * scale);
        canvas.save();
        canvas.clipRect(image.getImageX(), image.getImageY(), image.getImageX2(), image.getImageY2());
        paint.setColor(pressed ? 0xcc000000 : 0x99000000);
        canvas.drawRoundRect(button, dp(12), dp(12), paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(dp(12) * scale);
        canvas.drawText(label, button.centerX(), button.centerY() - (paint.ascent() + paint.descent()) / 2, paint);
        canvas.restore();
    }

    public boolean touch(MotionEvent event, float x, float y, ImageReceiver image, int slop) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = x;
            downY = y;
            tracking = pressed = key != null && button.contains(x, y) && NekoConfig.nebulaButton;
            if (tracking) invalidate.run();
            return tracking;
        }
        if (!tracking) return false;
        if (event.getPointerCount() != 1 || !button.contains(x, y)
                || Math.abs(x - downX) > slop || Math.abs(y - downY) > slop) pressed = false;
        if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            boolean click = pressed && event.getActionMasked() == MotionEvent.ACTION_UP
                    && event.getEventTime() - event.getDownTime() < ViewConfiguration.getLongPressTimeout();
            tracking = pressed = false;
            if (click) search(image);
        }
        invalidate.run();
        return true;
    }

    public void describe(AccessibilityNodeInfo info) {
        if (key == null || !NekoConfig.nebulaButton) return;
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.acc_action_nebula, getString(R.string.NebulaSearch)));
        if (!text.isEmpty()) {
            if (info.getContentDescription() != null) {
                info.setContentDescription(info.getContentDescription() + "\n" + text);
            } else {
                info.setText(android.text.TextUtils.concat(info.getText() == null ? "" : info.getText(), "\n", text));
            }
        }
    }

    public void search(ImageReceiver image) {
        if (key != null && key.equals(NebulaController.key(message))) NebulaController.search(message, image);
    }
}
