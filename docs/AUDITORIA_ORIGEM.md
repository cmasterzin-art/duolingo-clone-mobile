# Auditoria da origem

O clone inspecionado em 3 de dezembro de 2026 estava na branch `main`, no commit `d55da9588f92f08b3c704bd7efbf0bf131c0e5ca`, com árvore de trabalho limpa. O remoto `origin` apontava para o repositório de Sanidhya Kumar Verma. A auditoria consistiu em leitura do Git e dos arquivos do checkout. [Revisão examinada](https://github.com/sanidhyy/duolingo-clone/tree/d55da9588f92f08b3c704bd7efbf0bf131c0e5ca)

## Arquitetura e decisões de porte

| Área examinada | Evidência no clone | Decisão para o Android |
| --- | --- | --- |
| Estrutura educacional | `db/schema.ts` encadeia curso, unidade, lição, desafio e alternativas. O índice único do progresso combina usuário e desafio. | Adaptar a hierarquia e a noção de progresso por exercício para identificadores locais e estáveis. |
| Interface e servidor | `package.json`, `app/`, `components/` e `actions/` compõem uma aplicação Next.js, React, TypeScript e Tailwind, com autenticação Clerk. O quiz chama ações no servidor antes de confirmar cada resposta. | Criar telas Android e corrigir as respostas no dispositivo. |
| Persistência | `db/drizzle.ts` utiliza Drizzle e Neon/PostgreSQL. `scripts/prod.ts` exige conexão e começa apagando tabelas, inclusive de progresso e assinaturas. | Separar catálogo embarcado dos dados privados. Reservar migrações locais que preservem o histórico. |
| Economia e acesso | `constants.ts` define 5 corações e recarga por 10 pontos. `actions/challenge-progress.ts` bloqueia avanço sem corações fora de prática ou assinatura. `actions/user-progress.ts` reduz e recarrega corações. `user_subscription` guarda identificadores Stripe. | Descartar essas regras, tabelas, ações e integrações. O XP serve exclusivamente para acompanhar estudos. |
| Conteúdo | O seed repete a mesma sequência de exercícios de espanhol em dez posições de lição, com instruções em inglês. | Produzir material original para falantes de português. Ver [inventário](INVENTARIO_CURSOS.md). |
| Alimentação | O esquema e o seed descrevem somente o aprendizado. | Criar biblioteca, planejamento, cálculos e registros próprios. |

O checkout contém `README.md`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md` e `LICENSE`. A busca recursiva por `AGENTS.md` não encontrou arquivo. As orientações de contribuição se destinam ao upstream.

## Direitos e procedência

| Classe | Evidência | Uso definido para o porte |
| --- | --- | --- |
| Código e documentação do software | `LICENSE` declara MIT, © 2024 Sanidhya Kumar Verma. Cópias substanciais exigem a preservação dos avisos de autoria e permissão. | Referência para arquitetura e comportamento. |
| Textos pedagógicos | Frases curtas dentro de `scripts/prod.ts`. O clone traz uma licença geral do software e créditos ao tutorial Code with Antonio. Não há ficha editorial individual nem material em português. | Substituir por exercícios originais revisados. |
| Ilustrações, mascote, bandeiras e ícones | Há 24 SVGs em `public/`, além de ícones do aplicativo e capturas em outros diretórios. O README menciona Kenney, Flagpack e o tutorial. Não há inventário que relacione cada imagem a autor, arquivo de origem e licença. | Usar identidade e recursos próprios. As bandeiras tampouco demonstram a existência de cursos. |
| Tipografia | `app/layout.tsx` carrega Nunito via `next/font/google`. O Git não contém arquivos de fonte TTF ou WOFF. | Utilizar tipografia fornecida pelo Android. |
| Áudio | Seis MP3 de vocabulário espanhol, um MP3 de conclusão e dois WAV de feedback. O README menciona Freesound e ElevenLabs, sem identificar a origem ou os termos de cada gravação. | Excluir os nove arquivos. A atividade pode usar voz local instalada e alternativa textual. |

As seguintes referências apontam para o commit auditado. [licença](https://github.com/sanidhyy/duolingo-clone/blob/d55da9588f92f08b3c704bd7efbf0bf131c0e5ca/LICENSE), [créditos do projeto](https://github.com/sanidhyy/duolingo-clone/blob/d55da9588f92f08b3c704bd7efbf0bf131c0e5ca/README.md), [esquema](https://github.com/sanidhyy/duolingo-clone/blob/d55da9588f92f08b3c704bd7efbf0bf131c0e5ca/db/schema.ts) e [mídia distribuída na origem](https://github.com/sanidhyy/duolingo-clone/tree/d55da9588f92f08b3c704bd7efbf0bf131c0e5ca/public).
