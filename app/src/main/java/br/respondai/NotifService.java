package br.respondai;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lê as notificações do WhatsApp e publica ao lado uma notificação com a sugestão. */
public class NotifService extends NotificationListenerService {
    static final Map<String, Notification.Action> REPLIES = new HashMap<>();
    private final Map<String, String> last = new HashMap<>();

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        if (!pkg.equals("com.whatsapp") && !pkg.equals("com.whatsapp.w4b")) return;
        Notification n = sbn.getNotification();
        if ((n.flags & (Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_ONGOING_EVENT)) != 0) return;

        Notification.Action reply = null;
        if (n.actions != null) for (Notification.Action a : n.actions)
            if (a.getRemoteInputs() != null && a.getRemoteInputs().length > 0) { reply = a; break; }
        if (reply == null) return; // sem botão Responder não é uma mensagem

        Bundle x = n.extras;
        String name = String.valueOf(x.getCharSequence(Notification.EXTRA_TITLE, "Contato"));
        CharSequence text = x.getCharSequence(Notification.EXTRA_TEXT);
        StringBuilder conv = new StringBuilder();
        Parcelable[] msgs = x.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (msgs != null) {
            for (int i = Math.max(0, msgs.length - 8); i < msgs.length; i++) {
                Bundle m = (Bundle) msgs[i];
                boolean mine = m.getCharSequence("sender") == null && m.get("sender_person") == null;
                text = mine ? null : m.getCharSequence("text");
                conv.append(mine ? "Eu: " : "Outra pessoa: ").append(m.getCharSequence("text")).append('\n');
            }
        } else if (text != null) conv.append("Outra pessoa: ").append(text);
        if (text == null) return;

        String key = sbn.getKey();
        String msg = text.toString();
        String stamp = conv.toString();
        if (stamp.equals(last.put(key, stamp))) return; // WhatsApp republica a mesma notificação
        REPLIES.put(key, reply);

        Suggester.suggest(this, stamp, msg, (options, error) -> {
            if (!stamp.equals(last.get(key))) return; // chegou outra mensagem ou a original sumiu
            show(this, key, name, options, error);
        });
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        last.remove(sbn.getKey());
        REPLIES.remove(sbn.getKey());
        getSystemService(NotificationManager.class).cancel(sbn.getKey().hashCode());
    }

    static void show(Context c, String key, String name, List<String> options, String error) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("sug", "Sugestões", NotificationManager.IMPORTANCE_DEFAULT));
        int id = key.hashCode();
        Notification.Builder b = new Notification.Builder(c, "sug")
                .setSmallIcon(android.R.drawable.sym_action_chat)
                .setContentTitle("Sugestão para " + name)
                .setOnlyAlertOnce(true);
        if (error != null) {
            b.setContentText(error);
        } else {
            String s = options.get(0);
            b.setContentText(s).setStyle(new Notification.BigTextStyle().bigText(s));
            b.addAction(button(c, "enviar", "Enviar", key, name, options, id));
            b.addAction(button(c, "copiar", "Copiar", key, name, options, id));
            if (options.size() > 1) b.addAction(button(c, "outra", "Outra", key, name, options, id));
        }
        nm.notify(id, b.build());
    }

    private static Notification.Action button(Context c, String what, String label, String key, String name,
                                              List<String> options, int id) {
        Intent i = new Intent(c, ActionReceiver.class)
                .setData(Uri.parse("respondai://" + what + "/" + id))
                .putExtra("what", what).putExtra("key", key).putExtra("name", name)
                .putExtra("options", options.toArray(new String[0]));
        PendingIntent p = PendingIntent.getBroadcast(c, id, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(null, label, p).build();
    }

    static boolean send(Context c, String key, String text) {
        Notification.Action a = REPLIES.get(key);
        if (a == null) return false;
        Intent fill = new Intent();
        Bundle results = new Bundle();
        for (RemoteInput r : a.getRemoteInputs()) results.putCharSequence(r.getResultKey(), text);
        RemoteInput.addResultsToIntent(a.getRemoteInputs(), fill, results);
        try { a.actionIntent.send(c, 0, fill); return true; }
        catch (PendingIntent.CanceledException e) { return false; }
    }
}
