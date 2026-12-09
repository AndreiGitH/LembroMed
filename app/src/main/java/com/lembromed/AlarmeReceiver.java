package com.lembromed;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.util.List;

/**
 * Endereços tratados:
 *  r/ID/MIN              alarme diário do remédio
 *  adiado/ID/MIN/DIA     alarme adiado (não reagenda)
 *  agua, lev             lembretes por intervalo
 *  tomei/ID/MIN/DIA      botão "Tomei" da notificação
 *  adiar/ID/MIN/DIA      botão "Adiar 10 min"
 *  feito/TIPO/MIN/DIA    botão "Bebi um copo" / "Levantei"
 *  relat                 relatório diário
 */
public class AlarmeReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Uri u = i.getData();
        if (u == null || u.getHost() == null) { Agendador.reagendar(c); return; }
        List<String> s = u.getPathSegments();
        String host = u.getHost();
        try {
            switch (host) {
                case "r":
                case "adiado": {
                    long id = Long.parseLong(s.get(0));
                    int m = Integer.parseInt(s.get(1));
                    String dia = host.equals("adiado") ? s.get(2) : Dados.hoje();
                    Dados.Remedio r = Dados.achar(c, id);
                    if (r != null && !Dados.tomado(c, dia, id, m)) Notificador.remedio(c, r, m, dia);
                    if (host.equals("r")) Agendador.reagendar(c);
                    break;
                }
                case "agua":
                case "lev":
                    Notificador.intervalo(c, host, Dados.metaAtual(c, host));
                    Agendador.reagendar(c);
                    break;
                case "feito": {
                    String tipo = s.get(0);
                    Dados.cumprir(c, s.get(2), tipo, Integer.parseInt(s.get(1)), true);
                    c.getSystemService(NotificationManager.class).cancel(tipo.equals("agua") ? 1 : 2);
                    break;
                }
                case "relat":
                    Notificador.relatorio(c);
                    Agendador.reagendar(c);
                    break;
                case "tomei": {
                    long id = Long.parseLong(s.get(0));
                    int m = Integer.parseInt(s.get(1));
                    Dados.marcar(c, s.get(2), id, m, true);
                    c.getSystemService(NotificationManager.class).cancel(Notificador.idRemedio(id, m));
                    break;
                }
                case "adiar": {
                    long id = Long.parseLong(s.get(0));
                    int m = Integer.parseInt(s.get(1));
                    c.getSystemService(NotificationManager.class).cancel(Notificador.idRemedio(id, m));
                    Agendador.marcar(c, System.currentTimeMillis() + 10 * 60000L,
                        "adiado/" + id + "/" + m + "/" + s.get(2), true);
                    break;
                }
            }
        } catch (Exception e) {
            Agendador.reagendar(c);
        }
    }
}
