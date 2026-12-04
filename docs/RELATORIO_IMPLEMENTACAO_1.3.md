# Lingo Mobile 1.3

A 1.2 mostrava o progresso de idiomas em cartões uniformes e dava o mesmo peso visual a atalhos e à próxima lição. A 1.3 organiza a entrada pela próxima ação e combina capítulos conectados, tipografia sem serifa, botões com profundidade e recompensas vinculadas ao progresso real. O cachorrinho original aparece em dez poses, da retomada do estudo à celebração. [Capturas da 1.2 e da 1.3](VISUAL_OVERHAUL_1.3.md)

| Área | Mudanças |
| --- | --- |
| Início, navegação e Perfil | Retomada, cartões devidos, resumo do cardápio, ícones de aba próprios e tema claro/escuro. |
| Idiomas e revisão | Capítulos CEFR, percurso conectado, estados da lição, revisão cumulativa e atalhos para Imersão e Fala. |
| Exercícios e conclusão | Opções com seleção explícita, enunciados em balões, progresso animado, feedback pedagógico, resultados e próxima ação. |
| Alimentação | Resumo compacto, planejamento e consumo diferenciados, checklist, editor de porções, semana, compras e histórico. |

A trilha usa itens preguiçosos e chaves estáveis. O mascote e os ícones são vetoriais, e a home lê os resumos em uma corrotina de I/O. O ensaio de desempenho mede somente a abertura da atividade no emulador. [Dados e método](PERFORMANCE_1.3.md)

O primeiro lint detectou um problema na forma de publicar o estado da home. O carregamento passou a usar estado Compose explícito e uma corrotina com chave de data. A auditoria também expôs o custo de rolagem dos pares na 1.2. A 1.3 oferece duas colunas em largura regular e mantém os itens empilhados em telas estreitas ou fontes maiores. [Validação e limites](TESTES_1.3.md)

Uma instalação real sobre a 1.2, com a mesma assinatura, preservou a exportação lógica integral do SQLite da conta de teste. O manifesto do APK mantém o funcionamento offline e solicita acesso ao microfone para a prática oral. [Verificação da atualização](MIGRACAO_1.2_1.3.md)

A limpeza automática após os testes instrumentados desinstalou o app do emulador e removeu os dados locais do perfil principal. Esse incidente ocorreu após o teste de atualização. A cópia salva permitiu restaurar o perfil de teste e continuar a validação visual. [Registro do incidente e resultados](TESTES_1.3.md)

## Entrega

- [Lingo-Mobile-1.3-debug.apk](https://github.com/cmasterzin-art/duolingo-clone-mobile/releases/download/v1.3/Lingo-Mobile-1.3-debug.apk), anexo da release privada.
- SHA-256 `6ca63a872b42027b569d395e63b0861e116667a7cfee1ff79da04194853e86d5`
- Pacote `br.app.lingo.mobile`, versão `1.3`, código `4`, Android 8.0 ou superior.
- [Design System 3.0](DESIGN_SYSTEM_3.0.md) · [Mascote](MASCOTE_CACHORRINHO_1.3.md) · [Idiomas](IDIOMAS_UI_1.3.md) · [Alimentação](ALIMENTACAO_UI_1.3.md)
