# Lingo Mobile 1.0

Caderno Android para estudar inglês e espanhol em português e organizar refeições. Os cursos, o catálogo e os cálculos estão disponíveis desde a primeira abertura offline.

- **Início** mostra o progresso de estudo e o cardápio do dia.
- **Idiomas** reúne 9 lições de inglês e 7 de espanhol, com revisão de erros, prática livre e progresso por curso.
- **Alimentação** oferece 33 combinações de refeições e 9 bebidas, fichas editáveis, checklist e histórico. As porções do catálogo são referências ajustáveis.
- **Perfil** reúne tema, referências nutricionais opcionais e importação local de rótulos.

## Compilar no Windows

Requer JDK 17 ou compatível, Android SDK Platform 35 e Build Tools 34.0.0. Aponte `ANDROID_HOME` ou `sdk.dir` em `local.properties` para o SDK. O wrapper baixa as dependências na primeira compilação.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

O APK é gravado em `app\build\outputs\apk\debug\app-debug.apk` e funciona a partir do Android 8.0 (API 26). Abra o arquivo no aparelho para iniciar a instalação ou use `adb -s <serial-de-teste> install <caminho-do-apk>`. Em atualizações, mantenha o mesmo ID `br.app.lingo.mobile` e a mesma chave local de assinatura debug. A chave padrão do Gradle fica em `%USERPROFILE%\.android\debug.keystore` no Windows. Guarde uma cópia privada. O repositório exclui keystores.

## Importar um rótulo local

No Perfil, use **Importar rótulo JSON**. Os valores são referentes a `porcao_g` e campos em branco ou `null` ficam indisponíveis. Para o método de carboidratos, use `total`, `available` ou `unknown`.

```json
{
  "nome": "Exemplo sintético",
  "porcao_g": 100,
  "fonte": "Rótulo de exemplo",
  "metodo_carboidrato": "total",
  "nutrientes": {
    "kcal": 120,
    "proteina_g": 4,
    "carboidrato_g": 17,
    "gordura_g": 4,
    "fibra_g": null
  }
}
```

Consulte o [relatório da versão](docs/RELATORIO_IMPLEMENTACAO_1.0.md), o [registro de testes](docs/TESTES.md), as [fichas do catálogo](docs/FICHAS_ALIMENTARES.md) e as [fontes nutricionais](docs/FONTES_NUTRICIONAIS.md).
