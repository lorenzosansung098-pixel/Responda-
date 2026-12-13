package br.respondai;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import java.util.List;

/** Mostra um botão flutuante dentro das conversas do WhatsApp. Só lê a tela quando o botão é tocado. */
public class ScreenService extends AccessibilityService {
    private LinearLayout box;
    private String pkg;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        String p = String.valueOf(root.getPackageName());
        if (p.equals(getPackageName())) return;
        boolean chat = (p.equals("com.whatsapp") || p.equals("com.whatsapp.w4b"))
                && !root.findAccessibilityNodeInfosByViewId(p + ":id/entry").isEmpty();
        if (chat) { pkg = p; if (box == null) showButton(); }
        else hide();
    }

    private void showButton() {
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.END);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.y = getResources().getDisplayMetrics().heightPixels / 6;
        getSystemService(WindowManager.class).addView(box, lp);
        reset();
    }

    private void reset() {
        if (box == null) return;
        box.removeAllViews();
        box.addView(button("💡 Sugerir", v -> ask()));
    }

    private Button button(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(0xFF4338CA);
        b.setMaxWidth(getResources().getDisplayMetrics().widthPixels * 3 / 4);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(8, 8, 8, 8);
        b.setLayoutParams(p);
        b.setOnClickListener(l);
        return b;
    }

    private void ask() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || box == null) return;
        List<AccessibilityNodeInfo> msgs = root.findAccessibilityNodeInfosByViewId(pkg + ":id/message_text");
        StringBuilder conv = new StringBuilder();
        String lastOther = null;
        int width = getResources().getDisplayMetrics().widthPixels;
        Rect r = new Rect();
        for (int i = Math.max(0, msgs.size() - 10); i < msgs.size(); i++) {
            CharSequence t = msgs.get(i).getText();
            if (t == null) continue;
            msgs.get(i).getBoundsInScreen(r);
            boolean other = r.left < width - r.right; // balão encostado à esquerda
            conv.append(other ? "Outra pessoa: " : "Eu: ").append(t).append('\n');
            if (other) lastOther = t.toString();
        }
        box.removeAllViews();
        if (lastOther == null) {
            box.addView(button("Não achei mensagem recebida na tela ✕", v -> reset()));
            return;
        }
        LinearLayout asked = box;
        box.addView(button("Pensando… ✕", v -> { hide(); showButton(); }));
        View waiting = box.getChildAt(0);
        Suggester.suggest(this, conv.toString(), lastOther, (options, error) -> {
            if (box != asked || waiting.getParent() != asked) return; // saiu da conversa ou cancelou
            box.removeAllViews();
            if (error != null) box.addView(button(error + " ✕", v -> reset()));
            else {
                for (String s : options) box.addView(button(s, v -> fill(s)));
                box.addView(button("✕", v -> reset()));
            }
        });
    }

    /** Escreve no campo de mensagem. Quem toca em enviar é o usuário. */
    private void fill(String text) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null) {
            List<AccessibilityNodeInfo> entry = root.findAccessibilityNodeInfosByViewId(pkg + ":id/entry");
            if (!entry.isEmpty()) {
                Bundle b = new Bundle();
                b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
                entry.get(0).performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
            }
        }
        reset();
    }

    private void hide() {
        if (box != null) getSystemService(WindowManager.class).removeView(box);
        box = null;
    }

    @Override public void onInterrupt() { }
    @Override public void onDestroy() { hide(); super.onDestroy(); }
}
