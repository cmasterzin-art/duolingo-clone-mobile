# Design System 2.0 & UI/UX — Lingo Mobile 1.2

**Versão:** 1.2  
**Escopo:** Auditoria visual do aplicativo 1.1 em execução, tokens e componentes reutilizáveis (`DesignSystem.kt`, `Theme.kt`), acessibilidade e inspeção visual final nos temas claro e escuro em emulador offline (`Lingo_Offline_API35`).

---

## 1. Auditoria Visual da Versão 1.1

Durante a linha de base da versão 1.1 em execução offline no emulador `emulator-5562` (`Lingo_Offline_API35`, API 35), foram capturadas 5 telas iniciais e identificados os seguintes pontos de melhoria:

1. **Colisão crítica de texto em `NutritionScreen` (`DailyTotals`)**: a coluna direita de energia resumida e status parcial colidia horizontalmente na faixa estreita de totais diários, produzindo sobreposição legível como `"1880 · parcial—"` sobre o rótulo adjacente.
2. **Hierarquia visual homogênea**: cartões sem distinção clara de camada entre superfície de caderno (`surfaceCard`), área heroica de estudo e avisos semânticos (sucesso, atenção, erro, informação).
3. **Alvos de toque e semântica TalkBack incompletos**: controles secundários compactos sem garantia consistente de altura mínima de `48.dp` (`LingoTokens.minTouchTarget`) e seções sem `SemanticsProperties.Heading` nem regiões vivas (`LiveRegionMode.Polite`) para feedbacks de resposta.

---

## 2. Identidade Visual e Design System 2.0

Os tokens e componentes foram consolidados em [`Theme.kt`](../app/src/main/java/br/app/lingo/core/Theme.kt) e [`DesignSystem.kt`](../app/src/main/java/br/app/lingo/core/DesignSystem.kt), com novos vetores botânicos embarcados (`ic_lingo.xml`, `ic_plate_botanical.xml`, `ic_botanical_sprig.xml`):

- **Temas Claro e Escuro (`dayScheme` / `nightScheme` + `LingoSemanticColors`)**:
  - Superfície editorial clara em papel quente (`#FAF9F4` / cartão `#F4F3EC` com borda `#C7D0C5`) e verde-floresta primário (`#165E51`).
  - Superfície noturna em verde-escuro profundo (`#101813` / cartão `#18221C` com borda `#3B4A40`) e acento menta legível (`#9BD5BE`).
  - Tokens semânticos dedicados para estados (`success`, `warning`, `info`), herói (`heroBg`, `heroAccent`) e níveis CEFR (`cefrPreA1`, `cefrA1`, `cefrA2`) nos dois temas.
- **Tokens estruturais (`LingoTokens`)**:
  - Espaçamento: `LingoSpacing` (`xs = 4.dp`, `sm = 8.dp`, `md = 12.dp`, `lg = 16.dp`, `xl = 20.dp`, `xxl = 24.dp`).
  - Raios: `LingoRadius` (`sm = 10.dp`, `md = 16.dp`, `lg = 22.dp`, `pill = 999.dp`).
  - Alvo tátil mínimo: `LingoTokens.minTouchTarget = 48.dp`.
- **Componentes padronizados (`DesignSystem.kt`)**:
  - `LingoCard` — cartão editorial com borda, preenchimento consistente e variante clicável.
  - `LingoSectionHeader` — cabeçalho com `eyebrow`, título marcado como `SemanticsProperties.Heading`, subtítulo e slot lateral opcional.
  - `LingoBadge` / `LingoStatusBadge` — pílulas de status com `LingoTone` (`Neutral`, `Success`, `Warning`, `Info`, `Error`, `Accent`) e suporte a ícone opcional (**nunca dependente apenas de cor**).
  - `LingoFeedbackBanner` / `LingoFeedbackSurface` — banner com ícone contextual, texto e `LiveRegionMode.Polite` para anúncios dinâmicos no TalkBack.
  - `LingoMetricRow` — linha de métrica desenhada para impedir colisão horizontal de textos mesmo sob fontes ampliadas (`fontScale`).

---

## 3. Telas Reformuladas

- [`HomeScreen.kt`](../app/src/main/java/br/app/lingo/HomeScreen.kt): painel `"Meu dia"` com cartão heroico de continuação de estudo, resumo rápido de revisão FSRS e meta diária nutricional sem sobrecarga cognitiva.
- [`LanguagesScreen.kt`](../app/src/main/java/br/app/lingo/feature/languages/LanguagesScreen.kt): trilha com badges CEFR (`Pré-A1`, `A1`, `A2`), acesso direto a Diagnóstico opcional, Imersão (6 seções), Prática oral (Speaking Lab) e revisões direcionadas por unidade/dificuldade.
- [`StudyScreen.kt`](../app/src/main/java/br/app/lingo/feature/languages/StudyScreen.kt), [`ImmersionScreen.kt`](../app/src/main/java/br/app/lingo/feature/languages/ImmersionScreen.kt) e [`SpeakingLabScreen.kt`](../app/src/main/java/br/app/lingo/feature/speaking/SpeakingLabScreen.kt): controles de áudio `1.0x` / `0.75x`, banners de feedback pedagógico detalhado (13 categorias + 6 veredictos) e estúdio privado de fala sem barras de pontuação artificiais.
- [`NutritionScreen.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/NutritionScreen.kt) e [`FoodComparisonScreen.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/FoodComparisonScreen.kt): correção estrutural de `DailyTotals` (separação clara entre valor energético, selo `parcial` e metas restantes), atalhos de porção rápida e comparação lado a lado.
- [`ProfileScreen.kt`](../app/src/main/java/br/app/lingo/ProfileScreen.kt): seletor de tema (`Sistema`, `Claro`, `Escuro`), preferências de privacidade do Laboratório de Fala e controles de backup/restauração local.

---

## 4. Acessibilidade e Evidência Visual Pós-Auditoria

- **Teste automatizado ([`Accessibility12Test.kt`](../app/src/androidTest/java/br/app/lingo/validation/Accessibility12Test.kt))**: aprovado no emulador offline, validando `SemanticsProperties.Heading` e navegação completa pelas abas `"Meu dia"`, `"Idiomas"` (incluindo `"Imersão e prática"` e `"Laboratório de Fala"`), `"Alimentação"` (`"Resumo do dia"`) e `"Perfil"` (`"Meu perfil"`).
- **Inspeção visual por capturas reais**: 9 capturas de tela geradas na build final do emulador (`01_home_light.png` a `09_nutrition_dark.png`, fora do repositório) e inspecionadas manualmente confirmaram:
  - Correção completa da sobreposição anterior em `NutritionScreen` (`DailyTotals`).
  - Legibilidade, contraste e alinhamento corretos tanto no tema claro quanto no tema escuro em Home, Idiomas, Imersão, Prática Oral e Nutrição.
- **Limitação explícita:** a inspeção visual foi executada em emulador Android x86_64 API 35 (`Lingo_Offline_API35`), não em aparelho físico com TalkBack ativo em campo.
