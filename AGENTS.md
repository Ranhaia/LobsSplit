# AGENTS — Regras de Projeto & Operação por IA (LobsSplit)

Este arquivo define como agentes de IA (Antigravity, Claude Code, Cursor, Codex, Gemini CLI ou Android Studio Gemini) devem configurar, personalizar e evoluir o código do **LobsSplit**.

---

## 1. Pilares e Precedência
Antes de propor ou implementar qualquer alteração, o agente deve respeitar os documentos base na raiz do repositório:
1. [`README.md`](./README.md) — Guia de onboarding, setup guiado por IA e troubleshooting.
2. [`PRD.md`](./PRD.md) — Escopo, funcionalidades, gráficos, alertas, widget, metas e fases.
3. [`ARCHITECTURE.md`](./ARCHITECTURE.md) — Clean Architecture, modelo do Firestore/Storage, fluxo Open Finance (**Meu Pluggy**), regras de cálculo e segurança.
4. [`DESIGN_SYSTEM.md`](./DESIGN_SYSTEM.md) — Port fiel do **`R.DS`** para Jetpack Compose, tokens de cor, tipografia tabular (`tnum`) e gráficos.
5. `AGENTS.md` (este arquivo) — Regras obrigatórias de engenharia, privacidade e testes.

---

## 2. Regras Obrigatórias de Engenharia

1. **Idioma:**
   - Toda a interface do usuário (UI), rótulos, mensagens de erro e documentação devem estar em **Português do Brasil (PT-BR)**.
   - Nomes de código (classes, funções, variáveis, coleções do Firestore) devem estar em **Inglês claro e idiomático**.
2. **Fidelidade Visual ao `R.DS`:**
   - Usar a paleta e tokens mapeados em [`DESIGN_SYSTEM.md`](./DESIGN_SYSTEM.md) (`core/ui/theme/LobsColors.kt`).
   - Usar `fontFeatureSettings = "tnum"` em todos os `Text` composables com valores monetários.
   - Evitar cards aninhados e gradientes decorativos genéricos; respeitar bordas de `1.dp` (`RdsShapes.BorderWidth`) e raio `10.dp`/`14.dp`.
   - Suportar Light e Dark mode nativamente.
3. **Arquitetura Enxuta:**
   - Separar estritamente `core/` (tema e formatadores), `data/` (Firebase/Auth/AI/Receipt), `domain/` (models, calculators puros, parsers) e `ui/` (Compose screens, sheets, ViewModel).
4. **Precisão Financeira (Sem Ponto Flutuante):**
   - **Proibido** usar `Double` ou `Float` para armazenar ou somar dinheiro.
   - Usar sempre `Long` em centavos (`amountCents`, `balanceCents`), formatando para `R$ 0,00` apenas na UI (`CurrencyFormatter` / `NumberFormat.getCurrencyInstance(Locale("pt", "BR"))`).
5. **Separação Saldo Real vs. Reservas vs. Cartão de Crédito:**
   - Compras com `paymentMethod = CREDIT_CARD` atualizam apenas a fatura (`invoices`), **jamais** debitam `accounts.balanceCents`.
   - Metas/Reservas (`goals`) marcadas com `deductFromFreeBalance = true` são subtraídas do Saldo Real Livre sem alterar o saldo bancário real da conta.
   - Pagamento de fatura e transferências entre contas próprias usam `direction = TRANSFER` para não duplicar despesas nos gráficos por tag.
6. **Segurança e Privacidade (Zero Vazamento no Git):**
   - **Nunca** incluir chaves de API de bancos, credenciais da Pluggy (`PLUGGY_CLIENT_ID`, `PLUGGY_CLIENT_SECRET`), chaves Gemini ou `google-services.json` no código-fonte Android.
   - **Nunca** commitar `.firebaserc`, `firestore.rules`, `storage.rules`, `app/google-services.json`, `couple.config.local.json`, `local.properties`, `sync-pluggy/.env` ou `sync-pluggy/service-account.json`. Todos estão no `.gitignore`.
   - Para evoluir regras de segurança no repositório template, edite `firestore.rules.template` ou `storage.rules.template` e regenere os arquivos locais executando `node scripts/setup-couple.mjs --force`.
   - Sempre execute `node scripts/check-privacy.mjs` antes de qualquer commit ou push.
7. **Testabilidade:**
   - Manter cálculos financeiros e parsers em classes Kotlin puras em `domain/` com testes unitários (`JUnit`) cobrindo virada de mês, dia do fechamento e cartões com `dueDay <= closingDay`.
   - Rodar após alterações:
     - `node --test scripts/test/*.test.mjs`
     - `cd sync-pluggy && npm test`
     - `./gradlew testDebugUnitTest --no-daemon` (ou `.\gradlew.bat testDebugUnitTest --no-daemon` no Windows)

---

## 3. Fluxo Recomendado para Outra IA Configurando Este Template

Se você é um agente de IA ajudando um novo casal a colocar o LobsSplit no ar a partir deste repositório:

1. **Entrevista inicial:** Confirme os 2 e-mails que terão acesso ao Firebase Auth, o `FIREBASE_PROJECT_ID`, se querem personalizar nome/pacote/ícone e se desejam ativar IA (Google AI Studio) e/ou Open Finance (`Meu Pluggy`).
2. **Não invente nem exponha segredos:** Gere `.firebaserc`, `firestore.rules` e `storage.rules` exclusivamente via `node scripts/setup-couple.mjs`.
3. **Valide o setup antes de compilar:** Execute `node scripts/setup-couple.mjs --check` para garantir que `app/google-services.json`, `applicationId`, `.firebaserc` e as regras de segurança estão coerentes entre si.
4. **Valide testes e privacidade:** Antes de finalizar, rode `.\gradlew.bat testDebugUnitTest --no-daemon` (ou `./gradlew`) e `node scripts/check-privacy.mjs`.
5. **Siga o roteiro detalhado:** Utilize o runbook passo a passo em [`README.md`](./README.md).
