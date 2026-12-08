# LembroMed

App Android para lembrar de tomar os remédios, beber água e levantar da cadeira.

- Cadastre seus remédios com nome, dose e um ou mais horários por dia.
- Marque cada dose como tomada (na tela ou pelo botão **✓ Tomei** da notificação; também dá para **adiar 10 min**).
- Cada remédio pode ter seu próprio som, e a opção de repetir o som até você responder.
- Lembrete de **beber água** e de **levantar da cadeira**: intervalo, horário de início e fim e som configuráveis
  (levantar pode valer só em dias úteis).
- Os dados ficam só no celular de cada pessoa: cada usuário configura os próprios remédios.

## Instalar

Cada push compila o APK no GitHub Actions e publica em **Releases**. Baixe o `app-debug.apk` da versão mais recente.

Para o APK novo instalar por cima do antigo, crie o secret `DEBUG_KEYSTORE` (keystore em base64, o mesmo usado
no Alerta de Velocidade) em *Settings → Secrets and variables → Actions*.
