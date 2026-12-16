# Rotina inteligente · 1.4.1

## Widgets

A implementação mantém o receptor Glance da 1.4 para o **Cachorrinho**. O desenho é o mesmo do aplicativo, com o acessório equipado. O toque retoma a sessão ou abre a próxima lição. A sequência e a barra de XP usam o progresso diário.

**Idiomas** usa o curso selecionado, a próxima lição ou o treino em andamento, os cartões vencidos, as palavras vistas pela primeira vez hoje e o XP do dia. Abre a trilha.

**Alimentação** abre Hoje. Os dados ficam ocultos por padrão. Em Perfil, Lembretes, **Mostrar refeições no widget** permite exibir a próxima sugestão pendente e o estado de café da manhã, almoço, lanche e jantar. O widget não confirma consumo.

Os widgets recebem atualizações ao sair do aplicativo, no resgate de baús e nas mudanças relevantes do cardápio e da privacidade. Uma atualização periódica de seis horas cobre mudanças de dia e novos vencimentos durante a inatividade. O Android pode adiar esse trabalho.

## Lembretes

O Perfil mantém horários e interruptores separados. Cada categoria tem um canal Android e uma tarefa única do WorkManager. A permissão de notificações é pedida ao ligar uma categoria nos aparelhos que a exigem.

- Estudo considera tentativas, lições, cartões e atividades de imersão feitas no dia.
- Revisões verifica cartões vencidos no instante da execução.
- Refeições avisa apenas quando nenhuma das quatro refeições principais foi registrada.
- Planejamento semanal avisa aos domingos se a semana seguinte tiver menos de 28 refeições planejadas.

O silêncio inicial vai de 22h a 7h. Os dois horários podem ser alterados. Horários iguais desativam o silêncio. Um aviso que cair no intervalo silencioso é pulado. **Adiar 30 min** agenda uma tentativa para o mesmo dia e reavalia o estado antes de enviar. Desligar a categoria cancela a tarefa regular, o adiamento e sua notificação aberta. Os horários dependem da bateria e do agendamento do Android.

As preferências persistem em `learn_pref` e acompanham o backup local. O lembrete não inclui o nome das refeições nem termos do vocabulário.

## Verificação

`SmartRoutineScheduleTest` cobre limites dos períodos de silêncio e o agendamento semanal. `SmartRoutineTest` verifica privacidade, leitura de dados e a decisão de enviar com tarefas pendentes ou concluídas, usando um banco descartável. `WidgetHostTest` confere os três provedores instalados. No modo opcional de captura, cria um host temporário de teste, recebe as RemoteViews do Android e salva a tela no cache privado. Esse modo requer autorização temporária de vínculo de widgets no emulador de teste.
