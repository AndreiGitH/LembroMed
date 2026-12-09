package com.lembromed;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

public class MainActivity extends Activity {
    static final int BG = 0xFF0E1714, CARD = 0xFF182521, CHIP = 0xFF24352F, FG = 0xFFEAF4F0,
        MUT = 0xFF8DA69D, OK = 0xFF3ECF8E, ATRASO = 0xFFFFB74D, ESCURO = 0xFF06210F;
    static final int REQ_SOM = 1;
    static final Locale BR = new Locale("pt", "BR");

    LinearLayout raiz;
    Dados.Remedio editando;   // remédio aberto no diálogo de edição
    TextView somEditando;     // botão de som desse diálogo
    String somAlvo;           // "med", "agua" ou "lev"
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable relogio = new Runnable() {
        public void run() { montar(); h.postDelayed(this, 60000); }
    };

    // ---------- utilitários de layout ----------
    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    GradientDrawable fundo(int cor, float raio, int borda) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(cor);
        g.setCornerRadius(dp(raio));
        if (borda != 0) g.setStroke(dp(2), borda);
        return g;
    }

    TextView texto(String s, float tam, int cor, boolean negrito) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(tam);
        t.setTextColor(cor);
        if (negrito) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    TextView botao(String s, int cor, int corTexto) {
        TextView t = texto(s, 15, corTexto, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        t.setBackground(fundo(cor, 10, 0));
        return t;
    }

    LinearLayout.LayoutParams lp(int topo) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(topo);
        return p;
    }

    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(fundo(CARD, 14, 0));
        return c;
    }

    LinearLayout linha() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    LinearLayout.LayoutParams peso() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    // ---------- ciclo de vida ----------
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setPadding(dp(16), dp(24), dp(16), dp(40));
        sv.addView(raiz);
        setContentView(sv);
        if (Build.VERSION.SDK_INT >= 33
            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
        Agendador.reagendar(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        h.removeCallbacks(relogio);
        h.post(relogio);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(relogio);
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        montar();
    }

    // ---------- tela principal ----------
    void montar() {
        raiz.removeAllViews();
        String dia = Dados.hoje();
        raiz.addView(texto("LembroMed", 28, FG, true));
        String data = new SimpleDateFormat("EEEE, d 'de' MMMM", BR).format(new Date());
        raiz.addView(texto(data.substring(0, 1).toUpperCase(BR) + data.substring(1), 15, MUT, false));

        avisos();

        List<Dados.Remedio> l = Dados.remedios(this);
        int total = 0, feitos = 0;
        for (Dados.Remedio r : l) for (int m : r.horarios) {
            total++;
            if (Dados.tomado(this, dia, r.id, m)) feitos++;
        }
        if (total > 0) {
            String s = feitos == total ? "✓ Todas as " + total + " doses de hoje tomadas"
                : feitos + " de " + total + " doses tomadas hoje";
            raiz.addView(texto(s, 16, feitos == total ? OK : FG, true), lp(18));
        }
        if (l.isEmpty()) {
            LinearLayout c = card();
            c.addView(texto("Nenhum remédio cadastrado ainda.\nToque em “Adicionar remédio” para começar.", 15, MUT, false));
            raiz.addView(c, lp(18));
        }
        int agora = Dados.agoraMin();
        for (Dados.Remedio r : l) raiz.addView(cardRemedio(r, dia, agora), lp(10));

        TextView add = botao("+  Adicionar remédio", OK, ESCURO);
        add.setOnClickListener(v -> editar(null));
        raiz.addView(add, lp(14));

        raiz.addView(texto("Lembretes", 20, FG, true), lp(30));
        raiz.addView(cardLembrete("agua", "💧  Beber água"), lp(10));
        raiz.addView(cardLembrete("lev", "🧍  Levantar da cadeira"), lp(10));

        raiz.addView(texto("Desempenho", 20, FG, true), lp(30));
        raiz.addView(cardRelatorio(), lp(10));
    }

    View cardRelatorio() {
        SharedPreferences p = Dados.p(this);
        LinearLayout c = card();
        Relatorio.Dia d = Relatorio.calcular(this, Calendar.getInstance());
        if (d.total() == 0) {
            c.addView(texto("Cadastre remédios ou ligue os lembretes para acompanhar suas metas.", 14, MUT, false));
        } else {
            c.addView(texto("Hoje: " + d.feitos() + " de " + d.total() + " metas (" + d.pct() + "%)", 17,
                d.pct() >= 90 ? OK : FG, true));
        }
        TextView ver = botao("📊  Ver relatório (hoje e últimos 7 dias)", CHIP, FG);
        ver.setOnClickListener(v -> mostrarRelatorio());
        c.addView(ver, lp(12));

        Switch sw = new Switch(this);
        sw.setText("Resumo diário por notificação");
        sw.setTextColor(FG);
        sw.setTextSize(15);
        sw.setChecked(Dados.relatAtivo(this));
        sw.setOnCheckedChangeListener((b, on) -> {
            p.edit().putBoolean("relat_on", on).apply();
            Agendador.reagendar(this);
            montar();
        });
        c.addView(sw, lp(12));
        if (sw.isChecked()) {
            LinearLayout l = linha();
            l.addView(texto("Enviar às", 15, MUT, false), peso());
            TextView hb = botao(Dados.hhmm(Dados.relatHora(this)), CHIP, FG);
            hb.setOnClickListener(v -> escolherHora(Dados.relatHora(this), m -> salvarInt("relat_min", m)));
            l.addView(hb);
            c.addView(l, lp(10));
        }
        return c;
    }

    void mostrarRelatorio() {
        StringBuilder s = new StringBuilder();
        Calendar k = Calendar.getInstance();
        Relatorio.Dia hoje = Relatorio.calcular(this, k);
        s.append("HOJE\n").append(hoje.total() == 0 ? "Nenhuma meta hoje.\n" : hoje.texto()).append("\n\nÚLTIMOS 7 DIAS\n");
        SimpleDateFormat f = new SimpleDateFormat("EEE dd/MM", BR);
        for (int i = 1; i <= 7; i++) {
            k.add(Calendar.DAY_OF_MONTH, -1);
            Relatorio.Dia d = Relatorio.calcular(this, k);
            if (d.total() == 0) continue;
            s.append(f.format(k.getTime())).append(": ").append(d.feitos()).append("/").append(d.total())
                .append(" (").append(d.pct()).append("%)\n");
        }
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("📊 Relatório")
            .setMessage(s.toString().trim())
            .setPositiveButton("OK", null)
            .show();
    }

    void aviso(String msg, String acao, Runnable r) {
        LinearLayout c = card();
        c.setBackground(fundo(CARD, 14, ATRASO));
        c.addView(texto(msg, 14, FG, false));
        TextView b = botao(acao, ATRASO, ESCURO);
        b.setOnClickListener(v -> r.run());
        c.addView(b, lp(10));
        raiz.addView(c, lp(14));
    }

    void avisos() {
        if (Build.VERSION.SDK_INT >= 33
            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            aviso("As notificações estão bloqueadas: sem elas os lembretes não aparecem.", "Permitir notificações", () -> {
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                startActivity(i);
            });
        }
        if (!Agendador.exatoPermitido(this)) {
            aviso("Permita “Alarmes e lembretes” para os remédios tocarem na hora exata.", "Abrir configuração", () -> {
                try {
                    startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())));
                } catch (ActivityNotFoundException ignored) { }
            });
        }
        PowerManager pm = getSystemService(PowerManager.class);
        if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
            aviso("Para os lembretes não atrasarem, libere o LembroMed da economia de bateria.", "Liberar", () -> {
                try {
                    startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
                } catch (ActivityNotFoundException e) {
                    startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                }
            });
        }
    }

    View cardRemedio(Dados.Remedio r, String dia, int agora) {
        LinearLayout c = card();
        LinearLayout topo = linha();
        LinearLayout nomes = new LinearLayout(this);
        nomes.setOrientation(LinearLayout.VERTICAL);
        nomes.addView(texto("💊 " + r.nome, 18, FG, true));
        if (!r.dose.isEmpty()) nomes.addView(texto(r.dose, 14, MUT, false));
        topo.addView(nomes, peso());
        TextView ed = texto("✎", 22, MUT, false);
        ed.setPadding(dp(14), dp(4), dp(4), dp(4));
        topo.addView(ed);
        topo.setOnClickListener(v -> editar(r));
        c.addView(topo);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = linha();
        for (int m : r.horarios) {
            boolean ok = Dados.tomado(this, dia, r.id, m);
            boolean atrasado = !ok && m <= agora;
            TextView ch = texto((ok ? "✓ " : "") + Dados.hhmm(m), 16, ok ? ESCURO : FG, true);
            ch.setPadding(dp(16), dp(9), dp(16), dp(9));
            ch.setBackground(fundo(ok ? OK : CHIP, 20, atrasado ? ATRASO : 0));
            ch.setOnClickListener(v -> {
                Dados.marcar(this, dia, r.id, m, !ok);
                if (!ok) getSystemService(NotificationManager.class).cancel(Notificador.idRemedio(r.id, m));
                montar();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            p.rightMargin = dp(8);
            chips.addView(ch, p);
        }
        hs.addView(chips);
        c.addView(hs, lp(12));
        c.addView(texto("Toque no horário para marcar como tomado", 12, MUT, false), lp(6));
        return c;
    }

    String quando(long t) {
        if (t <= 0) return "—";
        Calendar k = Calendar.getInstance();
        String hoje = Dados.dia(k.getTime());
        k.add(Calendar.DAY_OF_MONTH, 1);
        String amanha = Dados.dia(k.getTime());
        Date d = new Date(t);
        String hora = new SimpleDateFormat("HH:mm", BR).format(d);
        String dia = Dados.dia(d);
        if (dia.equals(hoje)) return "hoje às " + hora;
        if (dia.equals(amanha)) return "amanhã às " + hora;
        return new SimpleDateFormat("EEEE", BR).format(d) + " às " + hora;
    }

    View cardLembrete(String tipo, String titulo) {
        SharedPreferences p = Dados.p(this);
        LinearLayout c = card();
        Switch sw = new Switch(this);
        sw.setText(titulo);
        sw.setTextColor(FG);
        sw.setTextSize(18);
        sw.setTypeface(Typeface.DEFAULT_BOLD);
        sw.setChecked(Dados.ativo(this, tipo));
        sw.setOnCheckedChangeListener((b, on) -> {
            p.edit().putBoolean(tipo + "_on", on).apply();
            Agendador.reagendar(this);
            montar();
        });
        c.addView(sw);
        if (!sw.isChecked()) return c;

        // metas de hoje: toque para marcar que cumpriu
        String dia = Dados.hoje();
        int agora = Dados.agoraMin();
        List<Integer> metas = Dados.metas(this, tipo, Calendar.getInstance());
        if (!metas.isEmpty()) {
            int feitos = 0;
            for (int m : metas) if (Dados.cumprido(this, dia, tipo, m)) feitos++;
            c.addView(texto("Hoje: " + feitos + " de " + metas.size()
                + (tipo.equals("agua") ? " copos" : " vezes"), 15, feitos == metas.size() ? OK : FG, true), lp(10));
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout chips = linha();
            for (int m : metas) {
                boolean ok = Dados.cumprido(this, dia, tipo, m);
                boolean atrasado = !ok && m <= agora;
                TextView ch = texto((ok ? "✓ " : "") + Dados.hhmm(m), 15, ok ? ESCURO : FG, true);
                ch.setPadding(dp(14), dp(8), dp(14), dp(8));
                ch.setBackground(fundo(ok ? OK : CHIP, 20, atrasado ? ATRASO : 0));
                ch.setOnClickListener(v -> {
                    Dados.cumprir(this, dia, tipo, m, !ok);
                    montar();
                });
                LinearLayout.LayoutParams lpc = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lpc.rightMargin = dp(8);
                chips.addView(ch, lpc);
            }
            hs.addView(chips);
            c.addView(hs, lp(8));
        }

        int iv = Dados.intervalo(this, tipo), ini = Dados.inicio(this, tipo), fim = Dados.fim(this, tipo);

        LinearLayout li = linha();
        li.addView(texto("A cada", 15, MUT, false), peso());
        TextView menos = botao("−", CHIP, FG);
        menos.setOnClickListener(v -> salvarInt(tipo + "_int", Math.max(15, iv - 15)));
        TextView val = texto(Dados.duracao(iv), 17, FG, true);
        val.setGravity(Gravity.CENTER);
        val.setMinWidth(dp(84));
        TextView mais = botao("+", CHIP, FG);
        mais.setOnClickListener(v -> salvarInt(tipo + "_int", Math.min(480, iv + 15)));
        li.addView(menos, new LinearLayout.LayoutParams(dp(48), dp(44)));
        li.addView(val);
        li.addView(mais, new LinearLayout.LayoutParams(dp(48), dp(44)));
        c.addView(li, lp(12));

        LinearLayout lj = linha();
        lj.addView(texto("Das", 15, MUT, false), peso());
        TextView bIni = botao(Dados.hhmm(ini), CHIP, FG);
        bIni.setOnClickListener(v -> escolherHora(ini, m -> {
            if (m >= fim) { toast("O início precisa ser antes do fim."); return; }
            salvarInt(tipo + "_ini", m);
        }));
        TextView bFim = botao(Dados.hhmm(fim), CHIP, FG);
        bFim.setOnClickListener(v -> escolherHora(fim, m -> {
            if (m <= ini) { toast("O fim precisa ser depois do início."); return; }
            salvarInt(tipo + "_fim", m);
        }));
        lj.addView(bIni);
        TextView as = texto("  às  ", 15, MUT, false);
        lj.addView(as);
        lj.addView(bFim);
        c.addView(lj, lp(10));

        if (tipo.equals("lev")) {
            Switch u = new Switch(this);
            u.setText("Só em dias úteis (seg–sex)");
            u.setTextColor(FG);
            u.setTextSize(15);
            u.setChecked(Dados.uteis(this, tipo));
            u.setOnCheckedChangeListener((b, on) -> {
                p.edit().putBoolean(tipo + "_uteis", on).apply();
                Agendador.reagendar(this);
                montar();
            });
            c.addView(u, lp(10));
        }

        TextView som = botao("🔔  Som: " + Dados.nomeSom(this, Dados.som(this, tipo)), CHIP, FG);
        som.setOnClickListener(v -> escolherSom(tipo, Dados.som(this, tipo)));
        c.addView(som, lp(12));

        LinearLayout rod = linha();
        rod.addView(texto("Próximo: " + quando(Agendador.proximoIntervalo(this, tipo)), 14, MUT, false), peso());
        TextView testar = botao("▶ Testar", CHIP, FG);
        testar.setOnClickListener(v -> Notificador.intervalo(this, tipo, -1));
        rod.addView(testar);
        c.addView(rod, lp(12));
        return c;
    }

    void salvarInt(String chave, int v) {
        Dados.p(this).edit().putInt(chave, v).apply();
        Agendador.reagendar(this);
        montar();
    }

    void escolherHora(int atual, IntConsumer ok) {
        new TimePickerDialog(this, (tp, hh, mm) -> ok.accept(hh * 60 + mm), atual / 60, atual % 60, true).show();
    }

    // ---------- seleção de som ----------
    void escolherSom(String alvo, String atual) {
        somAlvo = alvo;
        Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL);
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Escolha o som");
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false);
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, Settings.System.DEFAULT_NOTIFICATION_URI);
        if (atual != null && !atual.isEmpty())
            i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(atual));
        try {
            startActivityForResult(i, REQ_SOM);
        } catch (ActivityNotFoundException e) {
            toast("Este aparelho não tem seletor de sons.");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_SOM || res != RESULT_OK || data == null) return;
        Uri u = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
        String s = (u == null || u.equals(Settings.System.DEFAULT_NOTIFICATION_URI)) ? "" : u.toString();
        if ("med".equals(somAlvo)) {
            if (editando != null) editando.som = s;
            if (somEditando != null) somEditando.setText("🔔  Som: " + Dados.nomeSom(this, s));
        } else if (somAlvo != null) {
            Dados.p(this).edit().putString(somAlvo + "_som", s).apply();
            montar();
        }
    }

    // ---------- cadastro de remédio ----------
    EditText campo(String dica, String valor) {
        EditText e = new EditText(this);
        e.setHint(dica);
        e.setText(valor);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setSingleLine(true);
        return e;
    }

    void editar(Dados.Remedio original) {
        Dados.Remedio e = original == null ? new Dados.Remedio() : original.copia();
        if (original == null) e.id = System.currentTimeMillis();
        editando = e;

        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(dp(22), dp(8), dp(22), dp(4));
        EditText nome = campo("Nome do remédio", e.nome);
        EditText dose = campo("Dose (ex.: 1 comprimido)", e.dose);
        f.addView(nome);
        f.addView(dose, lp(4));
        f.addView(texto("Horários", 14, MUT, true), lp(16));

        LinearLayout hb = new LinearLayout(this);
        hb.setOrientation(LinearLayout.VERTICAL);
        f.addView(hb);
        Runnable[] redesenhar = new Runnable[1];
        redesenhar[0] = () -> {
            hb.removeAllViews();
            Collections.sort(e.horarios);
            if (e.horarios.isEmpty()) hb.addView(texto("Nenhum horário ainda", 14, MUT, false), lp(6));
            for (int m : new ArrayList<>(e.horarios)) {
                LinearLayout l = linha();
                l.addView(texto("⏰  " + Dados.hhmm(m), 18, FG, true), peso());
                TextView x = texto("✕", 20, MUT, false);
                x.setPadding(dp(16), dp(6), dp(6), dp(6));
                x.setOnClickListener(v -> { e.horarios.remove(Integer.valueOf(m)); redesenhar[0].run(); });
                l.addView(x);
                hb.addView(l, lp(6));
            }
        };
        redesenhar[0].run();

        TextView addH = botao("+ Adicionar horário", CHIP, FG);
        addH.setOnClickListener(v -> escolherHora(8 * 60, m -> {
            if (!e.horarios.contains(m)) e.horarios.add(m);
            redesenhar[0].run();
        }));
        f.addView(addH, lp(10));

        somEditando = botao("🔔  Som: " + Dados.nomeSom(this, e.som), CHIP, FG);
        somEditando.setOnClickListener(v -> escolherSom("med", e.som));
        f.addView(somEditando, lp(10));

        Switch ins = new Switch(this);
        ins.setText("Repetir o som até eu responder");
        ins.setChecked(e.insistente);
        f.addView(ins, lp(12));

        TextView testar = botao("▶ Testar lembrete", CHIP, FG);
        testar.setOnClickListener(v -> {
            Dados.Remedio t = e.copia();
            t.nome = nome.getText().toString().trim().isEmpty() ? "Teste" : nome.getText().toString().trim();
            t.dose = dose.getText().toString().trim();
            t.insistente = ins.isChecked();
            Notificador.remedio(this, t, Dados.agoraMin(), "teste");
        });
        f.addView(testar, lp(10));

        ScrollView sv = new ScrollView(this);
        sv.addView(f);
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(original == null ? "Novo remédio" : "Editar remédio")
            .setView(sv)
            .setPositiveButton("Salvar", null)
            .setNegativeButton("Cancelar", null);
        if (original != null) b.setNeutralButton("Excluir", (x, y) -> excluir(original));
        AlertDialog d = b.create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            e.nome = nome.getText().toString().trim();
            e.dose = dose.getText().toString().trim();
            e.insistente = ins.isChecked();
            if (e.nome.isEmpty()) { nome.setError("Informe o nome"); return; }
            if (e.horarios.isEmpty()) { toast("Adicione pelo menos um horário."); return; }
            List<Dados.Remedio> l = Dados.remedios(this);
            boolean trocou = false;
            for (int i = 0; i < l.size(); i++)
                if (l.get(i).id == e.id) { l.set(i, e); trocou = true; }
            if (!trocou) l.add(e);
            Dados.salvar(this, l);
            Agendador.reagendar(this);
            d.dismiss();
            montar();
        }));
        d.show();
    }

    void excluir(Dados.Remedio r) {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Excluir " + r.nome + "?")
            .setMessage("Os lembretes deste remédio deixam de tocar.")
            .setPositiveButton("Excluir", (x, y) -> {
                List<Dados.Remedio> l = Dados.remedios(this);
                for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).id == r.id) l.remove(i);
                Dados.salvar(this, l);
                Agendador.reagendar(this);
                montar();
            })
            .setNegativeButton("Cancelar", null)
            .show();
    }
}
