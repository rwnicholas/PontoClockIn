# Ponto Clock-in (Android)

Aplicativo Android nativo (Kotlin + Jetpack Compose + Material 3 + Room) para marcação rápida de ponto, com decisão automática de **Entrada/Saída**, lembretes automáticos para o próximo **Clock-in** nos dias em que houver entrada, e visualização/edição completa do dia atual e de dias anteriores.

## Funcionalidades

- **Tela inicial ultrarrápida**: relógio ao vivo e botão principal **Clock-in** que registra imediatamente a hora atual com retorno tátil e decide automaticamente se a batida é **Entrada** ou **Saída**.
- **Notificação automática do próximo Clock-in**: dispara somente nos dias em que você registrar uma **Entrada**. Agenda via `AlarmManager` (com restauração automática após reinicialização do aparelho via `BootCompletedReceiver`):
  - 1ª Entrada → avisa a **Saída (Intervalo)** após o 1º turno (padrão: 4h).
  - Saída (Intervalo) → avisa a **Entrada (Retorno)** após o intervalo (padrão: 1h).
  - 2ª Entrada → avisa a **Saída (Fim do expediente)** após o tempo restante para completar a jornada mínima diária (padrão: 8h totais).
  - Ao editar ou excluir batidas de hoje, o lembrete é recalculado automaticamente.
- **Configurações flexíveis**: ícone de engrenagem no topo permite ajustar a jornada mínima diária, tolerância diária do banco de horas (padrão: ±10 min), duração do 1º turno, intervalo, antecedência da notificação (em minutos) e ativar/desativar avisos.
- **Banco de Horas mensal**: na aba **Banco**, acompanhe mês a mês o saldo líquido (extras ou horas a compensar), considerando apenas os dias com batidas registradas e ignorando variações diárias dentro da tolerância configurada.
- **Importar e exportar CSV mensal**: na aba **Banco**, exporte os dias trabalhados do mês em CSV (`PontoClockIn-YYYY-MM.csv`) ou importe registros gerados por outro aplicativo seguindo o modelo em [`templates/worked-days-template.csv`](templates/worked-days-template.csv).

## Formato de Importação / Exportação (CSV)

O arquivo modelo fica em [`templates/worked-days-template.csv`](templates/worked-days-template.csv) (UTF-8, uma batida por linha):

```csv
date,time,type,note
2026-12-01,08:00,ENTRADA,Início do expediente
2026-12-01,12:00,SAIDA,Almoço
2026-12-01,13:00,ENTRADA,Retorno do almoço
2026-12-01,17:00,SAIDA,Fim do expediente
```

- `date`: data no formato ISO `YYYY-MM-DD`.
- `time`: horário em 24h (`HH:mm` ou `HH:mm:ss`).
- `type`: `ENTRADA` ou `SAIDA` (na importação também aceita `SAÍDA`, `IN`, `OUT`, `CLOCK_IN`, `CLOCK_OUT`).
- `note`: observação opcional (campos com vírgula ou aspas devem seguir padrão RFC 4180).
- Batidas idênticas (`date`, `time`, `type`) já existentes são ignoradas na importação para evitar duplicidade.
- **Visualização e edição de hoje e dias anteriores**:
  - Na aba **Clock-in**, visualize, adicione, altere (horário, tipo Entrada/Saída e observação) ou exclua batidas de hoje.
  - Na aba **Histórico**, navegue por qualquer data anterior usando as setas ou o seletor de calendário, veja o resumo de horas trabalhadas por dia e edite ou lance batidas retroativas.

## Requisitos para compilar

- **Android Studio** Ladybug (2024.2) ou mais recente
- **JDK 17**
- **Android SDK 35** (`minSdk = 26`, Android 8.0+)

## Como abrir e executar

1. Extraia o arquivo `PontoClockIn-Android.zip`.
2. Abra a pasta `PontoClockIn` no **Android Studio** (*File > Open*).
3. Aguarde a sincronização automática do Gradle.
4. Conecte um dispositivo Android (ou inicie um emulador) e clique em **Run** (`Shift + F10`).
5. Na primeira abertura em Android 13+, permita as notificações para receber os lembretes do próximo Clock-in.

## Estrutura do projeto

- `data/` — Banco local Room (`TimePunchEntity`, `TimePunchDao`, `PontoDatabase`), preferências de jornada (`SchedulePreferences`) e `PontoRepository`.
- `domain/` — Regras puras e testáveis: decisão automática de Entrada/Saída e cálculo de horas (`WorkdayCalculator`) e cálculo do próximo lembrete (`NextClockInCalculator`).
- `notification/` — Canal e exibição de notificações (`NotificationHelper`), agendamento via `AlarmManager` (`NextClockInScheduler`), `ClockInReminderReceiver` e `BootCompletedReceiver`.
- `ui/` — Telas Jetpack Compose (`ClockInScreen`, `HistoryScreen`), diálogos de edição/configuração (`PunchDialogs`, `SettingsDialog`) e `PontoViewModel`.
- `test/` — Testes unitários (`WorkdayAndNextClockInTest`) validando alternância Entrada/Saída, cálculo de horas e regras de notificação.

## Licença

Este projeto está licenciado sob a [Licença MIT](LICENSE).
