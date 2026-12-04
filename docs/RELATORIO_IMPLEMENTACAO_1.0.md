# Relatório de implementação 1.0

## Entrega

Projeto Android nativo em `C:\Users\cmast\Downloads\duolingo-clone-mobile`. O clone de referência `duolingo-clone` continuou limpo no commit `d55da9588f92f08b3c704bd7efbf0bf131c0e5ca`.

APK debug em `C:\Users\cmast\Downloads\Lingo-Mobile-1.0-debug.apk`. O build também grava `app\build\outputs\apk\debug\app-debug.apk` na pasta do projeto. A cópia entregue em Downloads e na Biblioteca é o arquivo assinado usado no roteiro pela interface. A recompilação após normalizar linhas vazias ao fim dos arquivos gerou o mesmo aplicativo funcional com outro binário no diretório de build. O SHA-256 desse segundo APK é 211888B63B5ED4011DB7422192303B5F427D282022878F5682F16813FA1F7EED. Os testes Gradle também passaram nessa recompilação.

```text
SHA-256 do APK  6D8D9D59DC40F949BABBFD7F5E23E477F1E112739A77F9C0AA91778138514F40
Certificado     022154F1885EF0867943B7F0D96E2ABBDA194A6F48EF2B1F5725419343FC2F42
```

O `apksigner verify` confirmou assinatura v2. A chave debug local é mantida fora do repositório para permitir atualizações no mesmo aparelho.

## Idiomas

Nove lições de inglês e sete de espanhol para falantes de português do Brasil. Os 96 exercícios incluem alternativas, digitação, ordem de palavras, lacunas, associação e escuta por voz local, com alternativa textual. Os cursos guardam progresso independente, tentativas, revisão, sessões, XP e conquistas. É possível repetir atividades sem limite.

## Alimentação

Quatorze combinações de café da manhã, oito de almoço, oito lanches, três jantares e nove bebidas. O cardápio persiste por dia e categoria. O planejamento permite sortear, escolher e editar. O consumo é confirmado manualmente, com horário e snapshot dos ingredientes e da composição. Os totais planejados e consumidos aparecem em colunas distintas.

O catálogo usa TACO e USDA FoodData Central. As fichas identificam equivalentes de preparo e lacunas de composição. Há duas fichas com composição integralmente indisponível, incluindo a tapioca simples e o modelo genérico para sucos coados sem equivalente medido. As gramagens dos modelos são referências editáveis. [Fontes e metadados](FONTES_NUTRICIONAIS.md) · [Modelos de refeições](FICHAS_ALIMENTARES.md)

## Ambiente

Windows com JDK 21, Gradle 8.9, AGP 8.7.3 e Android SDK 35. O dispositivo de testes foi o AVD `Lingo_Offline_API35`, serial `emulator-5562`, Android 15 AOSP, x86_64. A imagem AOSP não disponibilizava serviço de voz para testar reprodução sonora. O aparelho pessoal ficou fora da validação. Consulte o [registro dos comandos e fluxos](TESTES.md).
