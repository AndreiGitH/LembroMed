package com.lembromed;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.net.Uri;
import android.provider.Settings;

public class Notificador {

    /** O som de um canal não muda depois de criado: por isso cada som gera um canal próprio. */
    static String canal(Context c, String chave, String nome, String som, boolean alarme) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        Uri u = (som == null || som.isEmpty()) ? Settings.System.DEFAULT_NOTIFICATION_URI : Uri.parse(som);
        String id = chave + "_" + Integer.toHexString(u.toString().hashCode());
        if (nm.getNotificationChannel(id) == null) {
            for (NotificationChannel ch : nm.getNotificationChannels())
                if (ch.getId().startsWith(chave + "_")) nm.deleteNotificationChannel(ch.getId());
            NotificationChannel ch = new NotificationChannel(id, nome, NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(u, new AudioAttributes.Builder()
                .setUsage(alarme ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build());
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }
        return id;
    }

    static int idRemedio(long id, int m) { return (int) (Math.abs(id) % 100000) * 1440 + m; }

    static PendingIntent acao(Context c, String dado) {
        Intent i = new Intent(c, AlarmeReceiver.class);
        i.setAction("com.lembromed.ACAO");
        i.setData(Uri.parse("lembrete://" + dado));
        return PendingIntent.getBroadcast(c, 0, i,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static PendingIntent abrir(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, 1, i,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void remedio(Context c, Dados.Remedio r, int m, String dia) {
        String canal = canal(c, "rem_" + r.id, "Remédio: " + r.nome, r.som, true);
        String base = r.id + "/" + m + "/" + dia;
        Notification.Builder b = new Notification.Builder(c, canal)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("💊 Hora do remédio: " + r.nome)
            .setContentText((r.dose.isEmpty() ? "" : r.dose + " · ") + Dados.hhmm(m))
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(abrir(c))
            .setAutoCancel(true)
            .addAction(new Notification.Action.Builder((Icon) null, "✓ Tomei", acao(c, "tomei/" + base)).build())
            .addAction(new Notification.Action.Builder((Icon) null, "Adiar 10 min", acao(c, "adiar/" + base)).build());
        Notification n = b.build();
        if (r.insistente) n.flags |= Notification.FLAG_INSISTENT;
        c.getSystemService(NotificationManager.class).notify(idRemedio(r.id, m), n);
    }

    /** meta = minuto do lembrete (para marcar como cumprido); -1 = teste, sem botão. */
    static void intervalo(Context c, String tipo, int meta) {
        boolean agua = tipo.equals("agua");
        String canal = canal(c, tipo, agua ? "Beber água" : "Levantar da cadeira", Dados.som(c, tipo), false);
        Notification.Builder b = new Notification.Builder(c, canal)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(agua ? "💧 Hora de beber água" : "🧍 Hora de levantar e alongar")
            .setContentText(agua ? "Um copo agora ajuda o resto do dia." : "Levante, caminhe um pouco e alongue.")
            .setContentIntent(abrir(c))
            .setAutoCancel(true);
        if (meta >= 0)
            b.addAction(new Notification.Action.Builder((Icon) null, agua ? "✓ Bebi um copo" : "✓ Levantei",
                acao(c, "feito/" + tipo + "/" + meta + "/" + Dados.hoje())).build());
        c.getSystemService(NotificationManager.class).notify(agua ? 1 : 2, b.build());
    }

    static void relatorio(Context c) {
        Relatorio.Dia d = Relatorio.calcular(c, java.util.Calendar.getInstance());
        if (d.total() == 0) return;
        String canal = canal(c, "relat", "Relatório diário", "", false);
        String corpo = d.texto();
        Notification n = new Notification.Builder(c, canal)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("📊 Seu dia: " + d.pct() + "% das metas cumpridas")
            .setContentText(corpo.split("\n")[0])
            .setStyle(new Notification.BigTextStyle().bigText(corpo))
            .setContentIntent(abrir(c))
            .setAutoCancel(true)
            .build();
        c.getSystemService(NotificationManager.class).notify(3, n);
    }
}
