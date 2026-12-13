package br.respondai;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String what = i.getStringExtra("what"), key = i.getStringExtra("key");
        String[] options = i.getStringArrayExtra("options");
        if (what == null || key == null || options == null) return;
        if (what.equals("outra")) {
            List<String> rotated = new ArrayList<>(Arrays.asList(options));
            Collections.rotate(rotated, -1);
            NotifService.show(c, key, i.getStringExtra("name"), rotated, null);
            return;
        }
        if (what.equals("enviar")) {
            boolean ok = NotifService.send(c, key, options[0]);
            Toast.makeText(c, ok ? "Enviada" : "Não foi possível enviar. Abra o WhatsApp.", Toast.LENGTH_SHORT).show();
            if (!ok) return;
        } else {
            c.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("resposta", options[0]));
            Toast.makeText(c, "Copiada", Toast.LENGTH_SHORT).show();
        }
        c.getSystemService(NotificationManager.class).cancel(key.hashCode());
    }
}
