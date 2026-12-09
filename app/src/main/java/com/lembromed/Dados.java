package com.lembromed;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Armazenamento simples em SharedPreferences (remédios em JSON, doses tomadas por dia). */
public class Dados {

    public static class Remedio {
        long id;
        String nome = "", dose = "", som = "";
        boolean insistente;
        List<Integer> horarios = new ArrayList<>(); // minutos desde 00:00

        Remedio copia() {
            Remedio r = new Remedio();
            r.id = id; r.nome = nome; r.dose = dose; r.som = som; r.insistente = insistente;
            r.horarios = new ArrayList<>(horarios);
            return r;
        }

        JSONObject json() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("nome", nome); o.put("dose", dose); o.put("som", som);
            o.put("insistente", insistente);
            JSONArray a = new JSONArray();
            for (int m : horarios) a.put(m);
            o.put("horarios", a);
            return o;
        }

        static Remedio de(JSONObject o) {
            Remedio r = new Remedio();
            r.id = o.optLong("id");
            r.nome = o.optString("nome");
            r.dose = o.optString("dose");
            r.som = o.optString("som");
            r.insistente = o.optBoolean("insistente");
            JSONArray a = o.optJSONArray("horarios");
            if (a != null) for (int i = 0; i < a.length(); i++) r.horarios.add(a.optInt(i));
            Collections.sort(r.horarios);
            return r;
        }
    }

    static SharedPreferences p(Context c) {
        return c.getSharedPreferences("dados", Context.MODE_PRIVATE);
    }

    static List<Remedio> remedios(Context c) {
        List<Remedio> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p(c).getString("remedios", "[]"));
            for (int i = 0; i < a.length(); i++) l.add(Remedio.de(a.getJSONObject(i)));
        } catch (JSONException ignored) { }
        Collections.sort(l, (x, y) -> Integer.compare(
            x.horarios.isEmpty() ? 9999 : x.horarios.get(0),
            y.horarios.isEmpty() ? 9999 : y.horarios.get(0)));
        return l;
    }

    static void salvar(Context c, List<Remedio> l) {
        JSONArray a = new JSONArray();
        try { for (Remedio r : l) a.put(r.json()); } catch (JSONException ignored) { }
        p(c).edit().putString("remedios", a.toString()).apply();
    }

    static Remedio achar(Context c, long id) {
        for (Remedio r : remedios(c)) if (r.id == id) return r;
        return null;
    }

    static String dia(Date d) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d);
    }

    static String hoje() { return dia(new Date()); }

    static String chave(String dia, long id, int m) { return "t|" + dia + "|" + id + "|" + m; }

    static boolean tomado(Context c, String dia, long id, int m) {
        return p(c).getBoolean(chave(dia, id, m), false);
    }

    static void marcar(Context c, String dia, long id, int m, boolean v) {
        SharedPreferences.Editor e = p(c).edit();
        if (v) e.putBoolean(chave(dia, id, m), true); else e.remove(chave(dia, id, m));
        // limpa registros com mais de 90 dias
        Calendar k = Calendar.getInstance();
        k.add(Calendar.DAY_OF_MONTH, -90);
        String limite = "t|" + dia(k.getTime());
        for (String s : p(c).getAll().keySet())
            if (s.startsWith("t|") && s.compareTo(limite) < 0) e.remove(s);
        e.apply();
    }

    // ---------- metas de água/levantar (cada lembrete do dia é uma meta) ----------
    static String chaveMeta(String dia, String tipo, int m) { return "e|" + dia + "|" + tipo + "|" + m; }

    static boolean cumprido(Context c, String dia, String tipo, int m) {
        return p(c).getBoolean(chaveMeta(dia, tipo, m), false);
    }

    static void cumprir(Context c, String dia, String tipo, int m, boolean v) {
        SharedPreferences.Editor e = p(c).edit();
        if (v) e.putBoolean(chaveMeta(dia, tipo, m), true); else e.remove(chaveMeta(dia, tipo, m));
        Calendar k = Calendar.getInstance();
        k.add(Calendar.DAY_OF_MONTH, -90);
        String limite = "e|" + dia(k.getTime());
        for (String s : p(c).getAll().keySet())
            if (s.startsWith("e|") && s.compareTo(limite) < 0) e.remove(s);
        e.apply();
    }

    /** Horários (minutos) em que o lembrete de água/levantar toca no dia dado; vazio se não vale. */
    static List<Integer> metas(Context c, String tipo, Calendar d) {
        List<Integer> l = new ArrayList<>();
        if (!ativo(c, tipo)) return l;
        int dow = d.get(Calendar.DAY_OF_WEEK);
        if (uteis(c, tipo) && (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY)) return l;
        int iv = Math.max(15, intervalo(c, tipo));
        for (int m = inicio(c, tipo) + iv; m <= fim(c, tipo); m += iv) l.add(m);
        return l;
    }

    /** Meta mais próxima de agora (a do lembrete que acabou de tocar), ou -1. */
    static int metaAtual(Context c, String tipo) {
        int agora = agoraMin(), melhor = -1;
        for (int m : metas(c, tipo, Calendar.getInstance()))
            if (m <= agora + 5) melhor = m;
        return melhor;
    }

    // ---------- relatório diário ----------
    static boolean relatAtivo(Context c) { return p(c).getBoolean("relat_on", true); }
    static int relatHora(Context c) { return p(c).getInt("relat_min", 21 * 60); }

    static int agoraMin() {
        Calendar k = Calendar.getInstance();
        return k.get(Calendar.HOUR_OF_DAY) * 60 + k.get(Calendar.MINUTE);
    }

    static String hhmm(int m) { return String.format(Locale.US, "%02d:%02d", m / 60, m % 60); }

    static String duracao(int min) {
        if (min < 60) return min + " min";
        int h = min / 60, r = min % 60;
        return r == 0 ? h + "h" : h + "h" + String.format(Locale.US, "%02d", r);
    }

    // Lembretes por intervalo: tipo "agua" ou "lev"
    static int intervalo(Context c, String t) { return p(c).getInt(t + "_int", t.equals("agua") ? 120 : 60); }
    static int inicio(Context c, String t) { return p(c).getInt(t + "_ini", 8 * 60); }
    static int fim(Context c, String t) { return p(c).getInt(t + "_fim", 18 * 60); }
    static boolean uteis(Context c, String t) { return p(c).getBoolean(t + "_uteis", t.equals("lev")); }
    static boolean ativo(Context c, String t) { return p(c).getBoolean(t + "_on", false); }
    static String som(Context c, String t) { return p(c).getString(t + "_som", ""); }

    static String nomeSom(Context c, String s) {
        if (s == null || s.isEmpty()) return "Padrão";
        try {
            Ringtone rt = RingtoneManager.getRingtone(c, Uri.parse(s));
            if (rt != null) return rt.getTitle(c);
        } catch (Exception ignored) { }
        return "Personalizado";
    }
}
