# Lingo Mobile 1.3.1

Caderno Android offline para estudar inglês e espanhol em português e organizar refeições. Cursos, catálogo nutricional, medidas caseiras, áudios neurais embarcados e cálculos funcionam desde a primeira abertura sem internet.

- **Início** destaca a próxima lição ou a atividade em andamento, os cartões com revisão prevista e o cardápio do dia.
- **Interface 1.3** traz uma trilha com capítulos e nós conectados, feedback visual nas lições, o cachorrinho do Lingo e um resumo alimentar com detalhes expansíveis.
- **Idiomas** oferece **100 lições de inglês** e **50 lições de espanhol** (**1.864 exercícios** nos níveis Pré-A1, A1 e A2), motor determinístico de correção pedagógica (`PedagogicalGrader`) com 13 categorias de erro, vocabulário pessoal com **1.183 cartões** e FSRS-6, além da central **Imersão** (**24 histórias**, **30 diálogos**, **45 notas gramaticais**, **40 sessões auditivas**, **60 atividades de prática oral**, revisões contextualizadas e teste diagnóstico opcional) e do **Speaking Lab** offline.
- **Alimentação** preserva as **33 combinações iniciais e 9 bebidas** do catálogo (50 fichas alimentares auditadas), acrescenta **10 nutrientes estendidos** (sódio, açúcares totais, açúcares adicionados, gorduras saturadas, cálcio, ferro, potássio, magnésio, vitamina C e vitamina B12), **146 medidas caseiras verificadas** (IBGE POF 2008-2009 e referência de água USDA), calibração de medidas pessoais, edição rápida de porções, comparação lado a lado, modelos semanais, receitas personalizadas, despensa, lista de compras e exportação CSV local via Storage Access Framework.
- **Perfil** concentra tema claro/escuro/sistema, metas nutricionais opcionais, importação de rótulo JSON, resumo de medidas pessoais e backup/restauração local `.lingo` compatível com backups da 1.1 e da 1.2.

## Compilar no Windows

Requer JDK 17 ou compatível, Android SDK Platform 35 e Build Tools 34.0.0. Aponte `ANDROID_HOME` ou `sdk.dir` em `local.properties` para o SDK.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

O APK é gravado em `app\build\outputs\apk\debug\app-debug.apk` e requer Android 8.0 (API 26) ou superior. O aplicativo mantém o identificador `br.app.lingo.mobile`, a mesma chave local de assinatura debug (`%USERPROFILE%\.android\debug.keystore`) e **não solicita permissão `INTERNET`** (apenas `RECORD_AUDIO`, pedida em tempo de execução exclusivamente ao gravar no Speaking Lab).

## Atualizar, fazer backup e exportar CSV

Instale o APK 1.3.1 assinado diretamente sobre a versão 1.3 (`adb install -r`). A 1.3.1 mantém o esquema SQLite 3. As migrações existentes (`1 → 2 → 3` e `2 → 3`) atendem instalações mais antigas.

No Perfil, **Exportar backup** gera um arquivo `.lingo` v2 (esquema 3) em texto legível com checksum SHA-256. **Restaurar backup** aceita arquivos válidos da 1.1 (formato v1 / esquema 2) e da 1.2 (formato v2 / esquema 3) após validação em banco temporário e confirmação do usuário. No Histórico nutricional, **Exportar CSV** grava um arquivo `.csv` via Storage Access Framework sem envio externo.

## Relatórios técnicos

- [Relatório de implementação 1.3.1](docs/RELATORIO_IMPLEMENTACAO_1.3.1.md)

- [Relatório de implementação 1.3](docs/RELATORIO_IMPLEMENTACAO_1.3.md)
- [Design System 3.0](docs/DESIGN_SYSTEM_3.0.md)

- [Relatório consolidado 1.2](docs/RELATORIO_IMPLEMENTACAO_1.2.md)
- [Learning Engine 2.0](docs/LEARNING_ENGINE_2.0.md) · [Expansão curricular 1.2](docs/CURRICULUM_EXPANSION_1.2.md)
- [Neural Voice Engine 1.2](docs/NEURAL_VOICE_ENGINE_1.2.md) · [Speaking Lab 1.2](docs/SPEAKING_LAB_1.2.md)
- [Nutrition Engine 3.0](docs/NUTRITION_ENGINE_3.0.md) · [Design System 2.0](docs/DESIGN_SYSTEM_2.0.md)
- [Performance 1.2](docs/PERFORMANCE_1.2.md) · [Migração 1.1 → 1.2](docs/MIGRACAO_1.1_1.2.md)
- [Validação independente 1.2](docs/VALIDACAO_INDEPENDENTE_1.2.md) · [Testes 1.2](docs/TESTES_1.2.md)
