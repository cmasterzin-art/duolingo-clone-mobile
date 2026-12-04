# Validação técnica 1.3.1

## Isolamento

A comparação usa um AVD Android 15 criado para a 1.3.1. O APK de referência é o binário publicado da 1.3. O dispositivo permanece em modo avião. O roteiro usa apenas registros fictícios criados para o teste. O AVD de uso normal e o celular pessoal ficam fora do roteiro.

A tarefa `connectedDebugAndroidTest` foi tentada com o serial explícito do AVD dedicado. O AGP 8.7.3 falhou antes de iniciar a suíte porque o filtro tenta remover elementos de uma lista imutável. A mesma suíte foi executada pelo `AndroidJUnitRunner` via `adb -s <serial-do-avd-dedicado> shell am instrument -w -r`. O SQLite sintético foi copiado e sua restauração confirmada somente no AVD dedicado.

## Comandos

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug --offline --console=plain
.\gradlew.bat connectedDebugAndroidTest --serial <serial-do-avd-dedicado> --offline --console=plain
```

Os testes de UI verificam navegação e alteração de estado. A comparação de atualização por `adb install -r` usa o esquema SQLite 3, checagem de integridade e comparação das exportações lógicas. A restauração repõe a cópia no AVD isolado e repete as mesmas checagens. A auditoria de conteúdo compara os clipes do APK com o manifesto e confirma o certificado debug.

## Verificações de integração

A execução em checkout limpo revelou que o teste de áudio dependia de uma cópia gerada do manifesto em `tools/speech`. O teste passou a verificar o manifesto embarcado, mantém as verificações acústicas anteriores e compara o SHA-256 de cada clipe referenciado ao arquivo real.

Ao atualizar o AVD de teste da 1.3, o SQLite permaneceu no esquema 3. A cópia abrangia seis tentativas, uma lição concluída, uma sessão em andamento, uma revisão, quatro estados de cartão, quatro sugestões do dia, um consumo e uma preferência. O dump lógico antes e depois foi idêntico. Receitas pessoais não estavam preenchidas nesse roteiro de atualização e continuam cobertas pelos testes de persistência e backup.

O teste de SHA-256 apontou 13 entradas herdadas da 1.3 com metadados divergentes. As mídias foram comparadas byte por byte com o APK publicado da 1.3 e mantidas. Recalculei tamanho, hash e métricas dos 13 clipes a partir dos arquivos AAC existentes. O pico máximo decodificado nesse grupo foi 0,858821 e nenhuma amostra chegou a 0,99.


## Resultado final

- `assembleDebug` e `assembleDebugAndroidTest` concluídos.
- 66 testes JVM aprovados. Lint com zero erros e quatro avisos.
- 42 testes instrumentados aprovados no AVD escolhido. Os novos testes cobrem ancoragem e retomada do percurso, posição por curso, repetição de lição e confirmação rápida de consumo.
- A instalação do APK final sobre a 1.3, com a mesma assinatura debug, preservou o arquivo SQLite inteiro e os resultados das checagens de integridade e chaves estrangeiras.
- Em modo avião, foram exercitados confirmação, editor de porções, relatórios, histórico, planejamento, Biblioteca, retomada e repetição de lições. O registro comum foi confirmado em dois toques.
- Em 360 dp, as quatro categorias ficam visíveis e as quatro abas internas ocupam uma linha. Em 320 dp e fonte a 150%, as abas se distribuem em duas linhas com seus nomes inteiros.
- O AVD não trazia TalkBack. Validação de leitor de tela em uso e testes em dispositivo físico ficaram pendentes.
