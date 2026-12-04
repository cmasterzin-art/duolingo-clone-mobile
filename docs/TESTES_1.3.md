# Testes da 1.3

## Compilação local

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug --offline --console=plain
.\gradlew.bat connectedDebugAndroidTest --offline --console=plain
```

| Verificação | Resultado |
| --- | --- |
| APK debug | Build concluído |
| JVM | 66 aprovados, 0 falhas, 0 erros, 0 ignorados |
| Instrumentação Android | 40 aprovados, 0 falhas, 0 erros, 0 ignorados |
| Lint | 0 erros, 11 avisos, entre versões de dependências, recursos sem uso e estado de coleção existente |
| Manifesto do APK | Permissão `RECORD_AUDIO` e permissão de receptor interno. Ausência de `android.permission.INTERNET`. |
| Assinatura | Mesmo certificado debug da 1.2 |
| Atualização real | `adb install -r` sobre a 1.2, SQLite logicamente idêntico após a primeira abertura |

## Emulador Android

O emulador Android 15, API 35, x86_64, ficou em modo avião. As capturas de referência usam 1.080 × 2.280 px a 440 dpi. O percurso manual passou por Início, estados da trilha, lição, acerto, erro, conclusão, revisão, Imersão, atalho direto de escuta, Laboratório de Fala, cardápio, histórico e Perfil. A lição `Cumprimentos` foi respondida até a conclusão na 1.3, incluindo seleção, tradução digitada, ordenação, lacuna, associação e escuta. [Capturas comparáveis](VISUAL_OVERHAUL_1.3.md)

O emulador exibiu os temas claro e escuro. A checagem de semântica usa títulos, papéis de abas, nomes de ações e anúncios de feedback. Nos tokens da interface, o texto principal sobre o fundo mede 15,38:1 no claro e 14,81:1 no escuro. Os pares de feedback de acerto medem 10,18:1 e 8,30:1, e os de erro, 13,26:1 e 7,24:1.

Na compilação final, repeti Início e Idiomas a 320 dp e com fonte a 150%. O título `Apresentações` e o rótulo da aba `Alimentação` couberam em uma linha, e os atalhos continuaram roláveis. As configurações originais do emulador foram restauradas.

A primeira abertura da instalação limpa da 1.3, em modo avião, exibiu a próxima lição, o progresso inicial dos dois cursos e o resumo do cardápio.

A primeira execução instrumentada encontrou a expectativa antiga de versão 1.2 no teste de instalação. A expectativa passou para 1.3 e para um código maior que o da 1.2. As verificações de ID, SDK mínimo, backup automático e permissões continuaram no teste.

Ao encerrar `connectedDebugAndroidTest`, o gerenciador de testes desinstalou o app do AVD e apagou os dados locais da instalação do emulador. A validação anterior de atualização por `adb install -r` já tinha sido registrada e preservou o banco do perfil de teste. A cópia desse perfil foi usada para reinstalar a 1.3 e repetir a checagem visual. O perfil principal do AVD ficou sem os dados locais que tinha antes da suíte.

O emulador não trazia o TalkBack instalado. A validação em aparelho físico e a navegação completa com TalkBack ficaram pendentes. [Dados do teste de atualização](MIGRACAO_1.2_1.3.md)
