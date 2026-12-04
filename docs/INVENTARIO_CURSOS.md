# Inventário dos cursos da origem

O único seed rastreado, `scripts/prod.ts`, cadastra espanhol com instruções em inglês. O título do curso é `Spanish`. As cinco bandeiras em `public/` incluem Espanha, França, Itália, Croácia e Japão. Apenas a espanhola é referenciada na inserção de cursos. O checkout não traz curso de inglês, traduções para português ou outros cursos com conteúdo. [Seed no commit auditado](https://github.com/sanidhyy/duolingo-clone/blob/d55da9588f92f08b3c704bd7efbf0bf131c0e5ca/scripts/prod.ts)

## Estrutura real

| Unidade | Lições nominais, na ordem do seed | Conteúdo efetivo |
| --- | --- | --- |
| Unit 1, introdutória | Nouns, Verbs, Adjectives, Phrases, Sentences | Cada lição recebe a mesma sequência de oito exercícios de vocabulário. |
| Unit 2, intermediária pelo título | Nouns, Verbs, Adjectives, Phrases, Sentences | Repete a sequência inteira da primeira unidade. |

As contagens derivam da leitura dos laços e dos valores literais. O script geraria **80 desafios e 240 opções**, distribuídos por dez lições. Há oito enunciados distintos e seis respostas distintas. O quiz identifica a opção marcada como correta pelo ID. Cada desafio tem três alternativas, com uma única correta. O tipo `SELECT` inclui ilustração e áudio na alternativa. O tipo `ASSIST` usa a mesma seleção com texto e áudio. [Implementação do quiz](https://github.com/sanidhyy/duolingo-clone/blob/d55da9588f92f08b3c704bd7efbf0bf131c0e5ca/app/lesson/quiz.tsx)

| Ordem | Tipo | Termo em inglês | Resposta no seed | Áudio correspondente |
| --- | --- | --- | --- | --- |
| 1 | SELECT | the man | el hombre | es_man.mp3 |
| 2 | SELECT | the woman | la mujer | es_woman.mp3 |
| 3 | SELECT | the boy | el chico | es_boy.mp3 |
| 4 | ASSIST | the man | el hombre | es_man.mp3 |
| 5 | SELECT | the zombie | el zombie | es_zombie.mp3 |
| 6 | SELECT | the robot | el robot | es_robot.mp3 |
| 7 | SELECT | the girl | la nina | es_girl.mp3 |
| 8 | ASSIST | the zombie | el zombie | es_zombie.mp3 |

A sétima resposta perdeu a letra espanhola **ñ** em *niña*. As lições chamadas “Verbs” ou “Sentences” usam os mesmos substantivos das demais. O seed não oferece prática de conjugação, frases, digitação, lacunas ou associação de pares. Os arquivos de áudio carecem de identificação individual de autoria e licença no checkout. O inventário descreve somente o material distribuído no Git, sem consultar banco de usuários ou executar o seed.

O material didático do porte requer trilhas próprias para falantes de português. Os totais conferidos da edição Android estão no [relatório de implementação](RELATORIO_IMPLEMENTACAO_1.0.md).
