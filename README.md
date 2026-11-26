<div align="center">
  <img src="docs/assets/logo.jpg" alt="Logo do LobsSplit" width="96" />
  <h1>LobsSplit</h1>
  <p><strong>Controle financeiro conjunto para casais — Android Nativo + Firebase (Plano Gratuito Spark) + Open Finance Opcional</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/Firebase-Spark%20(Gratuito)-FFCA28?style=flat-square&logo=firebase&logoColor=black" alt="Firebase Spark" />
    <img src="https://img.shields.io/badge/Open%20Finance-Meu%20Pluggy%20(Opcional)-007A11?style=flat-square" alt="Open Finance" />
    <img src="https://img.shields.io/badge/License-MIT-171717?style=flat-square" alt="MIT License" />
  </p>
</div>

O **LobsSplit** é um aplicativo Android nativo criado para casais que dividem a vida financeira sem regras engessadas (como 50/50) e precisam saber, em tempo real, **quanto dinheiro realmente está livre** depois de descontar reservas e considerar boletos e faturas de cartão.

Este repositório é um **Template Público pronto para ser assumido por uma IA** (Antigravity, Claude Code, Cursor, Codex, Gemini CLI ou Android Studio Gemini): basta clicar em **Use this template → Create a new repository** (de preferência **Privado**), clonar e entregar o prompt abaixo para a sua IA guiar todo o setup e gerar o APK para o casal.

---

## O Que Já Está Implementado

- **Autenticação Privada por Whitelist:** Login por e-mail/senha no Firebase Auth (`AuthScreen`) com exigência de verificação de e-mail (`email_verified == true`) e regras do Firestore/Storage travadas exclusivamente para os 2 e-mails do casal.
- **Início (`HomeOverviewScreen`):** Visão consolidada com **Saldo Real Livre** (contas menos metas reservadas), **Saldo Projetado**, destaque de **Melhor Cartão Hoje** e resumo rápido das movimentações.
- **Cartões & Cronograma em 3 Níveis (`CardsScreen` + `TimelineScreen`):**
  - Algoritmo de **Melhor Cartão Hoje** (`BestCardCalculator`) considerando `closingDay`, `dueDay` e virada de mês (`dueDay <= closingDay`).
  - Projeção de faturas futuras (`InvoiceProjectionCalculator`) e suporte a cartões adicionais/virtuais (`subCards`) e seletor em árvore por banco (`CardTreeSelectSheet` + `BankBrand`).
  - Visão **Cronograma** navegável em 3 níveis (Cartão → Categorias → Descritivo cronológico), com classificação neutra (`TRANSFER`) para transferências entre contas próprias e pagamento de fatura.
- **Acertos & Boletos (`DebtsScreen` + `BillsScreen`):**
  - Cadastro de **Pessoas** (`debtPeople`) e valores **A Receber / A Pagar** (`personalDebts`) com abate parcial ou total integrado à conta bancária.
  - Controle de boletos e contas previstas (`scheduledBills`) com baixa rápida, recorrência, parcelas e código de barras.
- **Análises, Metas & Contas (`AnalyticsAndAccountsScreen`):**
  - Gastos por tag/categoria, metas e reservas abatíveis do saldo livre (`goals`), cadastro de contas correntes/poupança e leitura de cupons fiscais.
- **Lançamento Rápido, QR Code Fiscal & IA (`QuickAddSheet`, `ReceiptReviewSheet`, `AiAssistantSheet`):**
  - Lançamento rápido em `< 10s` (Despesa, Crédito, Boleto, Receita) com valores inteiros em centavos (`Long`) e alinhamento tabular (`tnum`).
  - Scanner de QR Code de cupom fiscal **NFC-e / SAT** (`FiscalReceiptParser` + `FiscalReceiptFetcher`).
  - Assistente de IA opcional sem chave embutida no APK: funciona com **chave gratuita do Google AI Studio** salva localmente no DataStore do aparelho (`AiSettingsStore`) ou via **Firebase AI Logic**.
- **Open Finance Diário Custo Zero (`sync-pluggy/`):** Script Node.js + workflow no GitHub Actions que sincroniza saldos, cartões, faturas e transações do **Meu Pluggy** (até 5 bancos gratuitos por CPF) e concilia boletos automaticamente sem precisar do plano pago Blaze.

---

## Prompt Pronto para Entregar à Sua IA

> Copie e cole o bloco abaixo na sua ferramenta de IA dentro da pasta clonada do repositório. Ela vai entrevistar você e executar toda a configuração passo a passo.

```text
Você é o agente responsável por configurar, validar e compilar o aplicativo Android LobsSplit para o meu casal a partir deste repositório template.

Antes de alterar qualquer arquivo, leia integralmente:
1. `README.md`
2. `AGENTS.md`
3. `ARCHITECTURE.md`

REGRAS OBRIGATÓRIAS:
- Siga as Fases 0 a 8 do `README.md` em ordem, validando cada checkpoint antes de avançar.
- Nunca commite ou exponha segredos, e-mails pessoais, `google-services.json`, `.firebaserc`, `firestore.rules`, `storage.rules` ou arquivos `.env` no Git.
- Todo cálculo monetário deve permanecer em centavos (`Long`, nunca `Double`/`Float`), e toda a UI deve continuar em PT-BR.

FLUXO DE EXECUÇÃO:
1. Fase 0: Verifique as ferramentas instaladas no ambiente (`java -version`, `node -v`, SDK Android) e rode os testes baseline (`node --test scripts/test/*.test.mjs`, `cd sync-pluggy && npm test` e `./gradlew testDebugUnitTest --no-daemon`).
2. Fase 1: Me faça uma entrevista rápida perguntando:
   - Os 2 e-mails reais que terão acesso exclusivo ao app;
   - O `FIREBASE_PROJECT_ID` que vamos usar (ou se ainda vamos criar o projeto no Firebase Console);
   - Se queremos manter a marca/pacote `LobsSplit` (`com.lobslab.lobssplit`) ou personalizar nome/package ID/ícone;
   - Quais módulos opcionais queremos ativar agora: Firebase Storage (anexos), Gemini API (chave gratuita do Google AI Studio no aparelho) e Open Finance diário (`Meu Pluggy` + GitHub Actions).
3. Fases 2 a 5: Execute as customizações escolhidas (se houver), me peça o `app/google-services.json` quando eu criar o projeto Firebase, gere os arquivos locais com `node scripts/setup-couple.mjs`, valide com `node scripts/setup-couple.mjs --check`, faça o deploy das regras com `npx -y firebase-tools@latest deploy --only firestore:rules,firestore:indexes`, compile os testes e gere/instale o APK.
4. Fases 6 a 8: Se eu quiser os módulos opcionais, me guie na configuração segura e, antes de qualquer commit ou push, rode obrigatoriamente `node scripts/check-privacy.mjs`.
```

---

## Estrutura do Repositório

```text
LobsSplit/
├── app/                                # Aplicativo Android (Kotlin + Jetpack Compose + Hilt + Firebase)
│   ├── build.gradle.kts                # Dependências, SDK 29..36, plugin google-services condicional
│   └── src/
│       ├── main/java/com/lobslab/lobssplit/
│       │   ├── core/                   # Tema R.DS (LobsColors, RdsShapes, RdsMotion, Type) e CurrencyFormatter
│       │   ├── data/                   # AuthRepository, FirestoreHouseholdRepository, AiSettingsStore, Receipt
│       │   ├── di/                     # FirebaseModule (Hilt)
│       │   ├── domain/                 # Modelos, calculadoras puras e parsers (NFC-e/SAT, IA)
│       │   └── ui/                     # Telas, Bottom Sheets, Root e ViewModel
│       └── test/                       # Testes unitários JUnit (calculadoras e parsers)
├── sync-pluggy/                        # Sincronizador diário Open Finance (Meu Pluggy -> Firestore)
├── scripts/                            # Automação para setup do casal e auditoria de privacidade
│   ├── setup-couple.mjs                # Gera .firebaserc, firestore.rules, storage.rules e valida --check
│   ├── check-privacy.mjs               # Bloqueia vazamento de segredos, e-mails reais e caminhos locais
│   └── test/                           # Testes unitários dos scripts (node:test)
├── docs/assets/logo.jpg                # Ícone ilustrativo do projeto para documentação
├── .github/workflows/
│   ├── ci.yml                          # Auditoria de privacidade + Node tests + Android unit tests
│   └── sync-pluggy-daily.yml           # Cron diário Pluggy (desativado até ENABLE_PLUGGY_SYNC=true)
├── .firebaserc.example                 # Template do .firebaserc
├── couple.config.example.json          # Template opcional de configuração do casal
├── firestore.rules.template            # Template versionado de Security Rules do Firestore
├── storage.rules.template              # Template versionado de Security Rules do Storage
├── firestore.indexes.json              # Índices do Firestore
├── firebase.json                       # Mapeamento de regras do Firebase CLI
├── PRD.md                              # Visão de produto e requisitos
├── ARCHITECTURE.md                     # Diagramas, esquema do Firestore e regras contábeis
├── DESIGN_SYSTEM.md                    # Especificação de tokens visuais R.DS para Compose
├── AGENTS.md                           # Regras de engenharia para agentes de IA
├── LICENSE                             # Licença MIT
└── README.md                           # Este guia
```

### Público (Versionado no Git) vs. Privado (Local / `.gitignore`)

| Arquivo no Template (Público) | Arquivo Gerado / Local (Privado no `.gitignore`) | Para Que Serve |
| :--- | :--- | :--- |
| `.firebaserc.example` | `.firebaserc` | Aponta o Firebase CLI para o seu `FIREBASE_PROJECT_ID` |
| `firestore.rules.template` | `firestore.rules` | Trava leitura/escrita do Firestore aos 2 e-mails verificados |
| `storage.rules.template` | `storage.rules` | Trava uploads/leitura de anexos no Storage aos 2 e-mails |
| `couple.config.example.json` | `couple.config.local.json` *(opcional)* | Armazena localmente ID do projeto e e-mails do casal |
| *(baixado no Firebase Console)* | `app/google-services.json` | Vincula o APK Android ao seu projeto Firebase |
| *(gerado pelo Android Studio)* | `local.properties` | Caminho local do Android SDK (`sdk.dir`) |
| `sync-pluggy/.env.example` | `sync-pluggy/.env` & `service-account.json` | Credenciais locais para rodar sync Pluggy na máquina |

---

## Runbook Passo a Passo (Fases 0 a 8)

> Cada fase indica quem executa: **`[IA]`** (o agente faz direto no terminal/código) ou **`[HUMANO]`** (ação no console web ou celular).

### Fase 0 — Pré-requisitos e Baseline `[IA]`
Ferramentas necessárias na máquina de build:
- **JDK 17+** (para Gradle / Android Gradle Plugin 8.13)
- **Android SDK** com `compileSdk 36` (mínimo `minSdk 29` / Android 10)
- **Node.js 20+** (testado em Node 22+ para scripts e `sync-pluggy`)
- **Firebase CLI** via `npx -y firebase-tools@latest` (não precisa instalar globalmente)
- **ADB / cabo USB ou depuração sem fio** *(opcional, para instalar direto no celular)*

**Comandos baseline (devem passar antes de começar):**
```bash
git clone https://github.com/Ranhaia/LobsSplit.git
cd LobsSplit

node --test scripts/test/*.test.mjs
cd sync-pluggy && npm ci && npm test && cd ..

# Linux / macOS:
./gradlew testDebugUnitTest --no-daemon

# Windows (PowerShell / CMD):
.\gradlew.bat testDebugUnitTest --no-daemon
```
> **Nota:** O plugin `com.google.gms.google-services` só é aplicado em `app/build.gradle.kts` quando `app/google-services.json` existe, permitindo rodar os testes unitários mesmo antes de criar o projeto Firebase.

---

### Fase 1 — Entrevista de Configuração `[IA entrevista HUMANO]`
A IA deve coletar com o usuário:
1. **E-mail 1** e **E-mail 2** (contas reais que serão usadas para login no app — podem ser Gmail ou qualquer provedor, pois o app usa **E-mail/Senha + link de verificação**).
2. **`FIREBASE_PROJECT_ID`** desejado (ex.: `financas-nosso-casal`).
3. **Personalização de marca:** manter `LobsSplit` (`com.lobslab.lobssplit`) ou fazer rebranding.
4. **Módulos opcionais:**
   - **Firebase Storage** (para anexar fotos/PDFs de boletos);
   - **IA no aparelho** (chave gratuita do Google AI Studio para leitura de cupons e busca assistida);
   - **Open Finance diário** (`Meu Pluggy` + GitHub Actions em repositório privado).

---

### Fase 2 — Personalização / Rebranding *(Opcional)* `[IA]`
Se o usuário quiser trocar nome, `applicationId`, ícone ou cores, altere apenas:
- **Nome exibido no app:** `app/src/main/res/values/strings.xml` (`app_name`) e título em `app/src/main/java/com/lobslab/lobssplit/ui/screens/AuthScreen.kt`.
- **Package / Application ID:** `applicationId` (e opcionalmente `namespace`) em `app/build.gradle.kts`.
  > **Importante:** O `applicationId` definido aqui **deve ser idêntico** ao `Nome do pacote Android` cadastrado no Firebase Console ao gerar o `app/google-services.json`.
- **Ícone e tela de loading:**
  - `app/src/main/res/drawable-nodpi/ic_launcher_logo.jpg` (ou `mipmap-*/ic_launcher*.webp` / `drawable/ic_launcher_foreground.xml`)
  - `app/src/main/res/drawable-nodpi/loading_m.png` e `loading_s.png` (usados na `AppLoadingScreen` em `LobsSplitRoot.kt`)
- **Paleta de cores:** `app/src/main/java/com/lobslab/lobssplit/core/ui/theme/LobsColors.kt` (preservando contraste AA e Light/Dark mode conforme `DESIGN_SYSTEM.md`).

---

### Fase 3 — Criar Projeto Firebase (Plano Gratuito Spark) `[HUMANO + IA]`
1. Acesse o [Firebase Console](https://console.firebase.google.com/) e clique em **Adicionar projeto** (mantenha no **Plano Spark gratuito**). Anote o **ID do projeto** (`FIREBASE_PROJECT_ID`).
2. **Authentication:**
   - Menu **Criação → Authentication → Vamos começar**.
   - Na aba **Sign-in method**, ative o provedor **E-mail/senha** (sem precisar ativar link sem senha).
3. **Cloud Firestore:**
   - Menu **Criação → Firestore Database → Criar banco de dados**.
   - Escolha a região **`southamerica-east1` (São Paulo)** e inicie em **modo de produção** (as regras serão enviadas na Fase 4).
4. **Registrar o App Android & Baixar `google-services.json`:**
   - Em **Configurações do projeto → Seus aplicativos**, clique no ícone **Android**.
   - Informe exatamente o `applicationId` de `app/build.gradle.kts` (padrão: `com.lobslab.lobssplit`).
   - Baixe o arquivo **`google-services.json`** e salve exatamente em:
     `app/google-services.json` *(já ignorado pelo `.gitignore`)*.
5. **Firebase Storage *(Opcional — para anexos de PDF/foto)*:**
   - Menu **Criação → Storage → Vamos começar**.
   - *Observação:* Em projetos novos, alguns consoles exigem vinculação de faturamento (Blaze) para inicializar o Storage. Se preferir manter o projeto 100% no plano Spark sem cartão, pule o Storage — o restante do app funciona normalmente sem anexos em nuvem.

---

### Fase 4 — Gerar Whitelist, Validar Setup & Implantar Regras `[IA]`
Com o `FIREBASE_PROJECT_ID`, os 2 e-mails e o `app/google-services.json` no lugar, a IA executa:

1. **Gerar `.firebaserc`, `firestore.rules` e `storage.rules` a partir dos templates:**
   ```bash
   node scripts/setup-couple.mjs \
     --project SEU_FIREBASE_PROJECT_ID \
     --email1 <SEU_EMAIL_1> \
     --email2 <SEU_EMAIL_2>
   ```
   *(Alternativa: copie `couple.config.example.json` para `couple.config.local.json`, preencha os dados reais e rode `node scripts/setup-couple.mjs`.)*

2. **Validar coerência entre `.firebaserc`, regras, `google-services.json` e `applicationId`:**
   ```bash
   node scripts/setup-couple.mjs --check
   ```
   O comando deve retornar saída `0` (`Tudo certo para compilar o APK e implantar as regras no Firebase.`).

3. **Login no Firebase CLI e deploy das regras:**
   ```bash
   npx -y firebase-tools@latest login
   npx -y firebase-tools@latest deploy --only firestore:rules,firestore:indexes
   ```
   Se você ativou o **Firebase Storage** na Fase 3, implante também:
   ```bash
   npx -y firebase-tools@latest deploy --only storage
   ```

---

### Fase 5 — Compilar, Instalar nos 2 Celulares & Primeiro Acesso `[IA + HUMANO]`
1. **Validar testes e gerar APK Debug:**
   ```bash
   # Linux / macOS:
   ./gradlew testDebugUnitTest assembleDebug --no-daemon

   # Windows:
   .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
   ```
   O APK será gerado em `app/build/outputs/apk/debug/app-debug.apk`.

2. **Instalar diretamente nos celulares via ADB *(opcional)*:**
   ```bash
   adb devices
   ./gradlew installDebug --no-daemon   # ou .\gradlew.bat installDebug --no-daemon
   ```
   Ou copie o `app-debug.apk` para os 2 celulares Android e autorize a instalação de fontes desconhecidas.

3. **Primeiro acesso do casal `[HUMANO]`:**
   - Em cada celular, abra o app, toque em **"Primeiro acesso? Criar conta"** e cadastre um dos e-mails da whitelist (e uma senha com 6+ caracteres).
   - **Passo obrigatório:** Abra a caixa de entrada do e-mail (verifique também Spam) e clique no **link de verificação** enviado pelo Firebase Auth.
   - Volte ao app e toque em **"Já confirmei meu e-mail"**.
   - *Por que isso é obrigatório?* As regras em `firestore.rules` e `storage.rules` exigem `request.auth.token.email_verified == true` além do e-mail estar na whitelist, impedindo que alguém crie uma conta com o e-mail de outra pessoa sem comprovar posse.

---

### Fase 6 — Recursos de IA *(Opcional)* `[HUMANO]`
O LobsSplit oferece leitura inteligente de cupons fiscais e busca assistida em linguagem natural sem expor chaves no código:
1. Gere uma chave gratuita no [Google AI Studio](https://aistudio.google.com/apikey).
2. No app, acesse a aba **Análises → Assistente IA (Gemini)** e cole a chave. Ela fica salva apenas no `DataStore` privado do dispositivo (`AiSettingsStore.kt`).
3. Opcionalmente, você também pode habilitar o **Firebase AI Logic** no Console do Firebase como backend padrão.

---

### Fase 7 — Sincronização Open Finance Diária com Meu Pluggy *(Opcional)* `[HUMANO + IA]`
Quer que contas bancárias, saldos, cartões, faturas e transações caiam automaticamente no app todo dia às 06:00 BRT sem pagar servidor?
1. **Pré-requisito de segurança:** O repositório do seu casal no GitHub **precisa estar como Privado** (nunca publique seus Secrets nem rode sync pessoal em repositório público).
2. Siga o guia completo em [`sync-pluggy/README.md`](./sync-pluggy/README.md) para:
   - Conectar até 5 bancos por CPF no [meu.pluggy.ai](https://meu.pluggy.ai/);
   - Gerar a chave `service-account.json` no Firebase Console;
   - Cadastrar os **GitHub Secrets** (`FIREBASE_SERVICE_ACCOUNT_JSON`, `PLUGGY_CPF1_*`, `PLUGGY_CPF2_*`);
   - Criar a **Repository Variable** `ENABLE_PLUGGY_SYNC` com valor `true` para liberar a execução automática em `.github/workflows/sync-pluggy-daily.yml`.

---

### Fase 8 — Auditoria de Privacidade Antes de Qualquer Commit `[IA]`
Sempre que fizer alterações no código ou nos templates e antes de dar `git commit` / `git push`:
```bash
node scripts/check-privacy.mjs
```
Se quiser validar também que o `git config user.email` está usando um endereço `@users.noreply.github.com`:
```bash
node scripts/check-privacy.mjs --check-git-identity
```

---

## Troubleshooting Rápido

| Sintoma | Causa Provável | Como Resolver |
| :--- | :--- | :--- |
| `PERMISSION_DENIED` no Firestore logo após login | E-mail ainda não verificado (`email_verified == false`), e-mail fora da whitelist ou regras não implantadas | Confirme o link de verificação no e-mail, toque em **"Já confirmei meu e-mail"**, confira os e-mails com `node scripts/setup-couple.mjs --check` e reimplante `firestore:rules`. |
| Build falha citando `google-services.json` ou `No matching client found for package name` | `app/google-services.json` ausente ou `applicationId` em `app/build.gradle.kts` diferente do registrado no Firebase Console | Baixe novamente o JSON para o `applicationId` exato e confirme com `node scripts/setup-couple.mjs --check`. |
| Erro `SDK location not found` no Gradle | `local.properties` ausente e `ANDROID_HOME` não definido | Abra o projeto uma vez no Android Studio ou crie `local.properties` com `sdk.dir=...` (já está no `.gitignore`). |
| `firebase deploy --only storage` pede plano Blaze | Storage ainda não inicializado ou console exige conta de faturamento para novos buckets | Pule o Storage e implante apenas `--only firestore:rules,firestore:indexes`; o app funciona 100% no plano Spark sem anexos em nuvem. |
| Workflow `Sync Meu Pluggy (Diário)` não roda no agendado | Proteção padrão do template mantém o cron desligado | No seu repositório **privado**, crie a variable `ENABLE_PLUGGY_SYNC=true` e preencha os Secrets descritos em `sync-pluggy/README.md`. |
| Alterei `firestore.rules` manualmente e perdi ou quero versionar no meu fork | `firestore.rules` é arquivo local ignorado pelo Git | Edite `firestore.rules.template` (ou `storage.rules.template`) e regenere os arquivos locais com `node scripts/setup-couple.mjs --force`. |

---

## Documentação Complementar

- [`PRD.md`](./PRD.md) — Visão de produto, módulos e roadmap.
- [`ARCHITECTURE.md`](./ARCHITECTURE.md) — Arquitetura Android, schema completo do Firestore e regras de cálculo.
- [`DESIGN_SYSTEM.md`](./DESIGN_SYSTEM.md) — Tokens visuais do Design System `R.DS` aplicados no Compose.
- [`AGENTS.md`](./AGENTS.md) — Regras obrigatórias de engenharia e segurança para agentes de IA.
- [`sync-pluggy/README.md`](./sync-pluggy/README.md) — Configuração passo a passo do Open Finance diário via Meu Pluggy.

---

## Licença

Distribuído sob a licença **MIT**. Veja [`LICENSE`](./LICENSE) para mais detalhes.
