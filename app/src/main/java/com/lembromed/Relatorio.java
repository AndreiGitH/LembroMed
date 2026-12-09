package com.lembromed;

import android.content.Context;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Calcula o desempenho de um dia: remédios tomados, copos de água e vezes que levantou. */
public class Relatorio {

    public static class Dia {
        int remTotal, remFeitos, aguaTotal, aguaFeitos, levTotal, levFeitos;
        List<String> esquecidos = new ArrayList<>();

        int total() { return remTotal + aguaTotal + levTotal; }
        int feitos() { return remFeitos + aguaFeitos + levFeitos; }
        int pct() { return total() == 0 ? 0 : Math.round(100f * feitos() / total()); }

        static String linha(String nome, int f, int t) {
            return nome + ": " + f + " de " + t + " (" + Math.round(100f * f / t) + "%)";
        }

        String texto() {
            StringBuilder s = new StringBuilder();
            if (remTotal > 0) s.append(linha("💊 Remédios", remFeitos, remTotal)).append('\n');
            if (aguaTotal > 0) s.append(linha("💧 Água (copos)", aguaFeitos, aguaTotal)).append('\n');
            if (levTotal > 0) s.append(linha("🧍 Levantar", levFeitos, levTotal)).append('\n');
            if (!esquecidos.isEmpty()) s.append("Doses não marcadas: ").append(String.join(", ", esquecidos)).append('\n');
            int p = pct();
            s.append(p >= 90 ? "Excelente! Você cumpriu quase tudo hoje."
                : p >= 70 ? "Bom dia! Dá para fechar ainda melhor amanhã."
                : p >= 40 ? "Metade do caminho. Amanhã é uma nova chance."
                : "Dia difícil. Amanhã tente responder aos lembretes assim que tocarem.");
            return s.toString();
        }
    }

    static Dia calcular(Context c, Calendar quando) {
        Dia d = new Dia();
        String dia = Dados.dia(quando.getTime());
        for (Dados.Remedio r : Dados.remedios(c)) for (int m : r.horarios) {
            d.remTotal++;
            if (Dados.tomado(c, dia, r.id, m)) d.remFeitos++;
            else d.esquecidos.add(r.nome + " " + Dados.hhmm(m));
        }
        for (int m : Dados.metas(c, "agua", quando)) {
            d.aguaTotal++;
            if (Dados.cumprido(c, dia, "agua", m)) d.aguaFeitos++;
        }
        for (int m : Dados.metas(c, "lev", quando)) {
            d.levTotal++;
            if (Dados.cumprido(c, dia, "lev", m)) d.levFeitos++;
        }
        return d;
    }
}
