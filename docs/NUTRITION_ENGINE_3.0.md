# Nutrition Engine 3.0 — Lingo Mobile 1.2

**Versão:** 1.2 (`versionCode = 3`, `LINGO_SCHEMA = 3`)  
**Objetivo:** Aumentar a precisão nutricional com fontes oficiais brasileiras e norte-americanas verificadas, medidas caseiras específicas por alimento e preparo, calibração pessoal de porções, registro rápido, comparação lado a lado, modelos semanais e exportação CSV local.

---

## 1. Auditoria da Versão 1.1 e Diretrizes de Integridade

- O catálogo da versão 1.1 foi integralmente preservado com seus **50 alimentos** (`Foods.kt`), **33 combinações alimentares** e **9 bebidas** (`Catalog.meals`, totalizando **42** entradas em `FoodLibrary.kt` / `Catalog.kt`).
- Nenhuma unidade implícita ou conversão não verificada foi inventada:
  - Alimentos sem medidas caseiras oficiais verificadas permanecem estritamente em **gramas (`g`)** ou **mililitros (`mL`)** (`11` alimentos do catálogo).
  - **`ADDED_SUGARS` (Açúcares adicionados)** nunca é derivado automaticamente a partir de **`TOTAL_SUGARS` (Açúcares totais)**: ambos permanecem armazenados separadamente e exibem `"?"` quando ausentes na fonte primária.
- Todos os cálculos de frações nutricionais usam aritmética `BigDecimal` em passagem única (`Nutrition.totals` e `Nutrition.extendedTotals` em [`Nutrition.kt`](../app/src/main/java/br/app/lingo/domain/nutrition/Nutrition.kt)).

---

## 2. Fontes Oficiais Verificadas e Extração

O extrator `tools/nutrition/extract_verified_data.py` processou localmente as bases oficiais baixadas durante o desenvolvimento:

| Fonte | Arquivo / Referência | Uso no Lingo Mobile 1.2 |
|---|---|---|
| **TACO — 4ª Edição** | `Taco-4a-Edicao.xlsx` (`322.270 B`) | Valores de sódio, cálcio, ferro, potássio, magnésio, vitamina C e ácidos graxos saturados (quando presentes na planilha `AGtaco3`) para alimentos TACO (`T*`). |
| **USDA SR Legacy (2018-04)** | `FoodData_Central_sr_legacy_food_csv_2018-04.zip` (`6.074.592 B`) | Nutrientes estendidos e medidas padrão de água (`U*`) quando não disponíveis na TACO. |
| **IBGE POF 2008–2009** | `liv50000.pdf` — *Tabela de Medidas Referidas para os Alimentos Consumidos no Brasil* (`3.032.908 B`) | **144** medidas caseiras brasileiras específicas por alimento, modo de preparo e utensílio. |

---

## 3. Medidas Caseiras Brasileiras e Calibração Pessoal

### 3.1 Tabela Oficial ([`HouseholdMeasures.kt`](../app/src/main/java/br/app/lingo/domain/nutrition/HouseholdMeasures.kt))

- Total de registros oficiais verificados: **146 medidas caseiras** cobrindo **39 alimentos** do catálogo (**144** da IBGE POF 2008–2009 + **2** da USDA para água).
- Cada registro modela explicitamente `(foodId, preparation, utensil, unitLabel, gramsPerUnit, sourceCitation)` — o mesmo utensílio possui gramagens distintas conforme o alimento (por exemplo, `"colher de sopa"` = `25,0 g` para arroz `T3`, `17,0 g` para feijão `T561`, `15,0 g` para azeite `T7`, `8,0 g` para aveia `T260`).
- **11 alimentos** sem correspondência verificada na tabela IBGE POF 2008–2009 (como `U170554`, `TAPIOCA`, `COADO`, `GOMA-GUACIRA`) permanecem propositalmente sem entradas em `HouseholdMeasures.forFood(...)`, operando em `g`/`mL`.

### 3.2 Medidas Pessoais ([`PersonalMeasureStore.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/PersonalMeasureStore.kt))

- Tabela dedicada `personal_measure` no SQLite (schema v3), **vazia por padrão** em instalações novas e migradas.
- Permite ao usuário calibrar utensílios da própria cozinha em balança doméstica (rótulo, unidade, `gramsPerUnit > 0`, observação) **sem sobrescrever ou contaminar** as medidas oficiais da tabela IBGE/USDA.

---

## 4. Nutrientes Estendidos e Cobertura Real ([`ExtendedNutrients.kt`](../app/src/main/java/br/app/lingo/domain/nutrition/ExtendedNutrients.kt))

Foram adicionados **10 nutrientes** ao domínio, agrupados em prioritários (`highPriority = true`) e complementares, com unidade e escala fixas (`mg`, `g` ou `µg`, sem conversão implícita):

| Nutriente (`ExtendedNutrient`) | Unidade | Prioridade | Lacunas explícitas no catálogo (`"?"` de 50 alimentos) | Motivo real das lacunas |
|---|---|---|---|---|
| `SODIUM` (Sódio) | `mg` | Alta | 0 / 50 | Cobertura completa via TACO / USDA / rótulo verificado |
| `TOTAL_SUGARS` (Açúcares totais) | `g` | Alta | **40 / 50 `"?"`** | A TACO 4ª ed. não publica açúcares totais para a maioria dos itens |
| `ADDED_SUGARS` (Açúcares adicionados) | `g` | Alta | **50 / 50 `"?"`** | Regra rígida de não derivar açúcares adicionados de açúcares totais |
| `SATURATED_FAT` (Gorduras saturadas) | `g` | Alta | **19 / 50 `"?"`** | 16 itens TACO sem linha correspondente em `AGtaco3` + 3 entradas manuais |
| `CALCIUM` (Cálcio) | `mg` | Complementar | — | Preenchido quando publicado na TACO/USDA |
| `IRON` (Ferro) | `mg` | Complementar | — | Preenchido quando publicado na TACO/USDA |
| `POTASSIUM` (Potássio) | `mg` | Complementar | — | Preenchido quando publicado na TACO/USDA |
| `MAGNESIUM` (Magnésio) | `mg` | Complementar | — | Preenchido quando publicado na TACO/USDA |
| `VITAMIN_C` (Vitamina C) | `mg` | Complementar | **14 / 50 `"?"`** | Itens sem análise publicada de ácido ascórbico na TACO/USDA |
| `VITAMIN_B12` (Vitamina B12) | `µg` | Complementar | **39 / 50 `"?"`** | A TACO 4ª ed. não publica vitamina B12 |

Sempre que qualquer ingrediente de uma refeição possuir `"?"` em um nutriente, o somatório preserva a indicação de completude parcial (`parcial`), evitando exibir zeros enganosos como se fossem ausência biológica do nutriente.

---

## 5. Registro Rápido, Comparação, Modelos Semanais e Exportação CSV

- **Registro e ajuste rápido inline** ([`QuickPortionStore.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/QuickPortionStore.kt), [`NutritionScreen.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/NutritionScreen.kt)): porções rápidas persistidas em `nutrition_quick_portion` (favoritas e usadas recentemente), ajustes rápidos de quantidade/medida caseira diretamente no fluxo do diário sem etapas redundantes.
- **Comparação lado a lado** ([`FoodComparison.kt`](../app/src/main/java/br/app/lingo/domain/nutrition/FoodComparison.kt), [`FoodComparisonScreen.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/FoodComparisonScreen.kt)): compara dois alimentos por massa equivalente ou porção selecionada, exibindo macros, os 10 nutrientes estendidos e marcação explícita de valores `"?"`.
- **Modelos semanais reutilizáveis** ([`PlannerState.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/PlannerState.kt), [`PlannerScreen.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/PlannerScreen.kt)): tabela `planner_week_template` armazena e reaplica cardápios semanais preservando snapshots de refeições.
- **Exportação CSV via SAF** ([`CsvExport.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/CsvExport.kt), [`HistoryScreen.kt`](../app/src/main/java/br/app/lingo/feature/nutrition/HistoryScreen.kt)): gera arquivos CSV locais do diário com energia, macronutrientes, nutrientes estendidos e status de completude via `ActivityResultContracts.CreateDocument` (sem permissão de armazenamento ampla e 100% offline).

---

## 6. Validação

- [`NutritionCatalogValidator.kt`](../app/src/main/java/br/app/lingo/domain/nutrition/NutritionCatalogValidator.kt): valida integridade referencial de `foodId`, tokens numéricos e ausência de erros no catálogo (`0` erros).
- Testes aprovados pós-última edição: `NutritionEngine3Test` (`7/7`), `NutritionEngineTest` (`9/9`), `Nutrition11DomainTest` (`5/5`), `PlannerRulesTest` (`5/5`), `Nutrition12StoreTest` (`2/2`), `Nutrition11StoreTest` (`1/1`) e `PlannerAcceptanceTest` (`5/5`).
