# Migração 1.1 → 1.2 & Backup Local — Lingo Mobile 1.2

**Identificador:** `br.app.lingo.mobile`  
**Versão:** `versionCode` `2 → 3` · `versionName` `"1.1" → "1.2"` · `LINGO_SCHEMA` `2 → 3`

---

## 1. Alterações de Schema SQLite ([`LingoDb.kt`](../app/src/main/java/br/app/lingo/core/LingoDb.kt))

A migração preserva integralmente todas as tabelas da versão 1.0 (`LINGO_SCHEMA = 1`) e da versão 1.1 (`LINGO_SCHEMA = 2`) e acrescenta **7 novas tabelas** via `createLingoSchemaV3(db)`:

1. `learn_diagnostic` — resultado do diagnóstico opcional por curso (`course`, `suggested_unit`, `score`, `total`, `completed_at`).
2. `learn_error_log` (+ índice `learn_error_log_course`) — histórico determinístico de erros por curso, exercício, categoria (`ErrorCategory`) e `concept_id` para alimentar o FSRS-6.
3. `immersion_progress` — progresso nas seções `story`, `dialogue`, `listening`, `speaking` e `grammar`.
4. `personal_measure` (+ índice `personal_measure_food`) — calibrações pessoais de utensílios (vazia por padrão; nunca altera a tabela oficial IBGE/USDA).
5. `nutrition_quick_portion` (+ índice `nutrition_quick_food`) — porções rápidas favoritas e recentes no diário alimentar.
6. `planner_week_template` — modelos semanais reutilizáveis de cardápio com snapshots JSON.
7. `speaking_pref` — preferências do Laboratório de Fala (incluindo retenção privada local opcional de gravações temporárias).

### Caminhos de atualização em `LingoDb.onUpgrade`

```kotlin
override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    require(oldVersion in 1 until newVersion && newVersion == LINGO_SCHEMA) {
        "Migração de esquema ausente: $oldVersion → $newVersion"
    }
    if (oldVersion < 2) createLingoSchemaV2(db)
    if (oldVersion < 3) createLingoSchemaV3(db)
}
```

- **1 → 3**: cria tabelas v2 e v3 mantendo todos os dados v1 (`learn_attempt`, `learn_finish`, `meal_plan`, `meal_consumption`, `nutrition_reference`, `food_label`).
- **2 → 3**: cria apenas as 7 tabelas v3 mantendo progresso de lições, estado FSRS-6 (`vocab_card`, `vocab_review`, `vocab_personal`), favoritos, receitas personalizadas, rótulos/metadados nutricionais, planejador semanal, snapshots históricos e tema (`app_preference`).

---

## 2. Compatibilidade de Identificadores Legados e Backup Local ([`LocalBackup.kt`](../app/src/main/java/br/app/lingo/core/LocalBackup.kt))

- **Identificadores preservados:** todos os 50 `foodId` da 1.1 (`T*`, `U*`, etc.), `mealId`s, `lessonId`s das 45 lições EN e 25 lições ES originais e IDs FSRS determinísticos baseados em SHA-256 permanecem compatíveis.
- **Formato de backup `.lingo`:**
  - Exportação atual na 1.2: `format = "lingo.local.backup"`, **`version = 2`**, **`schema = 3`**, `payload` JSON + integridade **`sha256`**.
  - Leitores, validadores e restauradores (`read()`, `validate()`, `restore()`) aceitam **tanto** backups da versão 1.1 (**`version = 1, schema = 2`**) **quanto** backups da versão 1.2 (**`version = 2, schema = 3`**), restaurando as tabelas legadas dentro do banco v3 e validando as 7 tabelas v3 quando presentes.

---

## 3. Verificação Real da Atualização 1.1 → 1.2

Além dos testes automatizados [`Migration11Test.kt`](../app/src/androidTest/java/br/app/lingo/validation/Migration11Test.kt), [`Migration12Test.kt`](../app/src/androidTest/java/br/app/lingo/validation/Migration12Test.kt), [`Backup11Test.kt`](../app/src/androidTest/java/br/app/lingo/validation/Backup11Test.kt) e [`Backup12Test.kt`](../app/src/androidTest/java/br/app/lingo/validation/Backup12Test.kt), foi executada a atualização real via `adb install -r` no emulador offline `Lingo_Offline_API35`:

1. Instalação da APK da versão 1.1 (`Lingo-Mobile-1.1-debug.apk`, `21.921.004 B`, mesma assinatura debug `022154f1885ef0867943b7f0d96e2abbda194a6f48ef2b1f5725419343fc2f42`), abertura e gravação de dados reais (`learn_session = 1`, `meal_plan = 4`, `app_preference = [('theme', 'system')]`, `user_version = 2`).
2. Atualização in-place (`adb install -r`) com `Lingo-Mobile-1.2-debug.apk` e abertura offline.
3. Inspeção direta do SQLite `lingo-local.db` após o upgrade:
   - `PRAGMA user_version` = **`3`**
   - `PRAGMA foreign_key_check` = **`0` erros**
   - `learn_session = 1`, `meal_plan = 4`, `app_preference = [('theme', 'system')]` integralmente preservados.
4. Reinstalação in-place validada também sobre o APK final pós-auditoria (`29.519.257 B`).
