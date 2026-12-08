package com.lembromed;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

/** Agenda todos os alarmes. Cada alarme é identificado por um endereço "lembrete://...". */
public class Agendador {

    static PendingIntent pi(Context c, String dado) {
        Intent i = new Intent(c, AlarmeReceiver.class);
        i.setAction("com.lembromed.ALARME");
        i.setData(Uri.parse("lembrete://" + dado));
        return PendingIntent.getBroadcast(c, 0, i,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static boolean exatoPermitido(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        return c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    /** relogio=true usa setAlarmClock (o mais confiável; usado para remédios). */
    static void marcar(Context c, long quando, String dado, boolean relogio) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = pi(c, dado);
        try {
            if (!exatoPermitido(c)) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
            } else if (relogio) {
                PendingIntent abrir = PendingIntent.getActivity(c, 0,
                    new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(quando, abrir), p);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
        }
    }

    static long proximaDiaria(int min) {
        Calendar k = Calendar.getInstance();
        k.set(Calendar.HOUR_OF_DAY, min / 60);
        k.set(Calendar.MINUTE, min % 60);
        k.set(Calendar.SECOND, 0);
        k.set(Calendar.MILLISECOND, 0);
        if (k.getTimeInMillis() <= System.currentTimeMillis()) k.add(Calendar.DAY_OF_MONTH, 1);
        return k.getTimeInMillis();
    }

    /** Próximo lembrete de água/levantar dentro da janela configurada; -1 se desligado. */
    static long proximoIntervalo(Context c, String tipo) {
        if (!Dados.ativo(c, tipo)) return -1;
        int iv = Math.max(15, Dados.intervalo(c, tipo));
        int ini = Dados.inicio(c, tipo), fim = Dados.fim(c, tipo);
        boolean uteis = Dados.uteis(c, tipo);
        long agora = System.currentTimeMillis();
        Calendar d = Calendar.getInstance();
        for (int dia = 0; dia < 8; dia++) {
            int dow = d.get(Calendar.DAY_OF_WEEK);
            if (!(uteis && (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY))) {
                for (int m = ini + iv; m <= fim; m += iv) {
                    Calendar k = (Calendar) d.clone();
                    k.set(Calendar.HOUR_OF_DAY, m / 60);
                    k.set(Calendar.MINUTE, m % 60);
                    k.set(Calendar.SECOND, 0);
                    k.set(Calendar.MILLISECOND, 0);
                    if (k.getTimeInMillis() > agora) return k.getTimeInMillis();
                }
            }
            d.add(Calendar.DAY_OF_MONTH, 1);
        }
        return -1;
    }

    static void reagendar(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        SharedPreferences p = Dados.p(c);
        for (String s : p.getStringSet("agendados", new HashSet<>())) am.cancel(pi(c, s));
        Set<String> novos = new HashSet<>();
        for (Dados.Remedio r : Dados.remedios(c)) {
            for (int m : r.horarios) {
                String d = "r/" + r.id + "/" + m;
                marcar(c, proximaDiaria(m), d, true);
                novos.add(d);
            }
        }
        for (String tipo : new String[]{"agua", "lev"}) {
            long t = proximoIntervalo(c, tipo);
            if (t > 0) { marcar(c, t, tipo, false); novos.add(tipo); }
        }
        p.edit().putStringSet("agendados", novos).apply();
    }
}
