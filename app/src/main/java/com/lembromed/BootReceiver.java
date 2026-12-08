package com.lembromed;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Alarmes somem ao reiniciar o celular ou mudar o relógio: refaz tudo. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Agendador.reagendar(c);
    }
}
