package tw.nekomimi.nekogram.nebula;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

import java.util.ArrayList;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.nebula.NebulaCache.Key;
import tw.nekomimi.nekogram.nebula.NebulaResultLayout.Content;
import tw.nekomimi.nekogram.nebula.NebulaResultLayout.Target;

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
    private boolean displayed, loaded;
    private Content content;
    private Target copyTarget;
    private boolean copying;
    private float copyX, copyY;
    private boolean tracking, pressed;
    private float downX, downY;

    public NebulaOverlay(Runnable remeasure, Runnable invalidate) {
        this.remeasure = remeasure;
        this.invalidate = invalidate;
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    public void bind(MessageObject photo, MessageObject.GroupedMessages album) {
        tracking = pressed = copying = false;
        copyTarget = null;
        layout.reset();
        button.setEmpty();
        message = photo;
        group = album;
        key = NebulaController.key(photo);
        displayed = loaded = false;
        content = content();
        NebulaController.observe(this, true);
    }

    public void detach() {
        NebulaController.observe(this, false);
        message = null;
        group = null;
        key = null;
        content = null;
        layout.reset();
        copyTarget = null;
        copying = false;
        button.setEmpty();
        tracking = pressed = false;
    }

    CheatbotMedia source(Key requested) {
        return displayed && requested.equals(key) && requested.equals(NebulaController.key(message))
                ? new CheatbotMedia(message) : null;
    }

    private Content content() {
        var targets = new ArrayList<Target>();
        StringBuilder lines = new StringBuilder();
        if (group == null) {
            NebulaResultLayout.append(lines, targets, key, 0);
        } else {
            int index = 0;
            for (MessageObject item : group.messages) {
                if (item.type == MessageObject.TYPE_PHOTO || item.type == MessageObject.TYPE_VIDEO
                        || item.type == MessageObject.TYPE_GIF) {
                    NebulaResultLayout.append(lines, targets, NebulaController.key(item), ++index);
                }
            }
        }
        return new Content(lines.toString(), targets);
    }

    void changed(Key changed) {
        if (changed != null && !changed.equals(key) && group == null) return;
        if (changed == null || !content.equals(content())) remeasure.run();
        else invalidate.run();
    }

    public boolean hasResult() {
        return content != null && !content.text().isEmpty();
    }

    public int measure(int width) {
        return layout.measure(content.text(), width);
    }

    public void drawResult(Canvas canvas, float x, float y, int color, float alpha) {
        if (NekoConfig.nebulaButton) layout.draw(canvas, x, y, color, alpha);
    }

    public void drawButton(Canvas canvas, ImageReceiver image, boolean shown) {
        button.setEmpty();
        if (!shown || key == null || !image.getVisible() || !NekoConfig.nebulaButton) return;
        boolean ready = message.mediaExists || (!key.video() && image.hasImageLoaded());
        if ((!displayed || ready && !loaded) && image.getParentView() != null
                && image.getParentView().isAttachedToWindow()) {
            canvas.save();
            boolean visible = canvas.clipRect(image.getImageX(), image.getImageY(), image.getImageX2(), image.getImageY2());
            canvas.restore();
            if (visible) {
                displayed = true;
                loaded = ready;
                NebulaController.mediaVisible(key, ready);
            }
        }
        if (key.video()) return;
        String label = getString(NebulaController.buttonLabel(key));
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

    public boolean touchResult(MotionEvent event, float x, float y, int slop) {
        if (content == null || !NekoConfig.nebulaButton) return false;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            copyX = x;
            copyY = y;
            copyTarget = layout.hit(content.targets(), x, y);
            copying = copyTarget != null;
            return copying;
        }
        if (!copying) return false;
        if (event.getPointerCount() != 1 || Math.abs(x - copyX) > slop || Math.abs(y - copyY) > slop
                || layout.hit(content.targets(), x, y) != copyTarget) copyTarget = null;
        if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
            Target target = copyTarget;
            copying = false;
            copyTarget = null;
            if (action == MotionEvent.ACTION_UP && target != null
                    && event.getEventTime() - event.getDownTime() < ViewConfiguration.getLongPressTimeout()) {
                copy(target);
            }
        }
        return true;
    }

    private static void copy(Target target) {
        if (AndroidUtilities.addToClipboard(target.name()) && AndroidUtilities.shouldShowClipboardToast()) {
            Toast.makeText(ApplicationLoader.applicationContext, getString(R.string.TextCopied), Toast.LENGTH_SHORT).show();
        }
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
        if (!key.video()) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.acc_action_nebula, getString(R.string.NebulaSearch)));
        String text = content.text();
        if (!text.isEmpty()) {
            if (info.getContentDescription() != null) {
                info.setContentDescription(info.getContentDescription() + "\n" + text);
            } else {
                info.setText(android.text.TextUtils.concat(info.getText() == null ? "" : info.getText(), "\n", text));
            }
        }
    }

    public void search(ImageReceiver image) {
        Key requested = key;
        if (requested == null || requested.video() || !requested.equals(NebulaController.key(message))) return;
        if (NebulaController.search(message, image, null)) return;
        var view = image.getParentView();
        if (view == null || !view.isAttachedToWindow()) return;
        MessageObject original = message;
        new AlertDialog.Builder(view.getContext())
                .setTitle(getString(R.string.NebulaSearch))
                .setMessage(getString(R.string.NebulaProtectedConfirm))
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.Send), (dialog, which) -> {
                    if (message == original && requested.equals(key) && view.isAttachedToWindow()
                            && image.getParentView() == view && requested.equals(NebulaController.key(original))) {
                        NebulaController.search(original, image, requested);
                    }
                }).show();
    }
}
