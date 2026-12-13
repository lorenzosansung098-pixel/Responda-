package br.respondai;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Arrays;

public class MainActivity extends Activity {
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        SharedPreferences p = Suggester.prefs(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);

        text("1. Ative as permissões");
        button("Permitir notificações do Respondaí", () -> {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        });
        button("Ler notificações do WhatsApp", () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        button("Botão dentro do WhatsApp (Acessibilidade)", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        text("2. Inteligência artificial (opcional)\nCom uma chave do Google AI Studio, o texto das conversas é enviado ao Google para gerar as respostas. Sem chave, o app usa respostas prontas e nada sai do celular.");
        EditText key = field("Chave da API", p.getString("key", ""));
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText model = field("Modelo", p.getString("model", Suggester.DEFAULT_MODEL));
        String[] tones = {"Simpático", "Direto", "Formal", "Divertido"};
        Spinner tone = new Spinner(this);
        tone.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, tones));
        tone.setSelection(Math.max(0, Arrays.asList(tones).indexOf(p.getString("tone", tones[0]))));
        root.addView(tone);
        button("Salvar", () -> {
            p.edit().putString("key", key.getText().toString()).putString("model", model.getText().toString())
                    .putString("tone", tone.getSelectedItem().toString()).apply();
            Toast.makeText(this, "Salvo", Toast.LENGTH_SHORT).show();
        });
    }

    private void text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(16);
        t.setPadding(0, 24, 0, 12);
        root.addView(t);
    }

    private EditText field(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setText(value);
        root.addView(e);
        return e;
    }

    private void button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        root.addView(b);
    }
}
