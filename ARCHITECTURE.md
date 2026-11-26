# ARCHITECTURE — LobsSplit

> **Objetivo:** Documentar a arquitetura técnica enxuta (Clean Architecture + Kotlin + Jetpack Compose + Material 3), fluxo de dados bancários (**Meu Pluggy**), modelo de dados do Firebase, gráficos (**Vico**), alertas (**WorkManager**), widget (**Jetpack Glance**) e segurança.

---

## 1. Visão Geral e Fluxo de Dados

```mermaid
flowchart TD
    subgraph Devices ["Dispositivos do Casal (Android Nativo — Kotlin + Compose + R.DS)"]
        A1["App Android Cônjuge 1 (Clean Arch: core / data / domain / ui)"]
        A2["App Android Cônjuge 2 (Clean Arch: core / data / domain / ui)"]
        W1["Planejado: Widget Tela Inicial (Jetpack Glance)"]
        WM["Planejado: Alertas Locais (WorkManager)"]
        N1["Opcional: NotificationListenerService"]
        A1 --- W1
        A1 --- WM
        A1 --- N1
    end

    subgraph Firebase ["Google Firebase (Plano Spark — Auth, Firestore & Storage)"]
        Auth["Firebase Auth (Whitelist 2 E-mails Verificados)"]
        FS[("Cloud Firestore (Offline-First + Realtime)")]
        ST[("Firebase Storage (Anexos PDF / Fotos de Boletos - Opcional)")]
        AILogic["Firebase AI Logic ou Chave Google AI Studio Local"]
    end

    subgraph OpenFinance ["Open Finance Diário (Opcional — Sem Plano Blaze)"]
        GHA["GitHub Actions / Runner Node.js (sync-pluggy/)"]
        P1["Meu Pluggy CPF 1 (Até 5 Bancos)"]
        P2["Meu Pluggy CPF 2 (Até 5 Bancos)"]
        Banks["Bancos via Open Finance BC"]
    end

    A1 <-->|"Login + Token"| Auth
    A2 <-->|"Login + Token"| Auth
    A1 <-->|"Leitura/Escrita Tempo Real"| FS
    A2 <-->|"Leitura/Escrita Tempo Real"| FS
    A1 <-->|"Upload/Download Boletos"| ST
    A1 -->|"Categorização / Leitura de Cupom"| AILogic

    GHA <-->|"Sync Diário / Manual"| P1
    GHA <-->|"Sync Diário / Manual"| P2
    GHA -->|"Admin SDK: saldos, transações e conciliação"| FS

    P1 <-->|"Consentimento Oficial BC"| Banks
    P2 <-->|"Consentimento Oficial BC"| Banks
```

### Estrutura de Camadas no App Android
Adotamos uma arquitetura enxuta e modular em Kotlin + Jetpack Compose reativa via `Flow`:
```text
com.lobslab.lobssplit
 ├── core/
 │    ├── ui/theme/        # Port dos tokens do R.DS (LobsColors, RdsShapes, RdsMotion, Theme, Type)
 │    └── util/            # Formatação monetária BRL/centavos (CurrencyFormatter) e BitmapLoader
 ├── data/
 │    ├── ai/              # AiSettingsStore (DataStore local) + FirebaseReceiptAiService
 │    ├── auth/            # AuthRepository (Firebase Auth + verificação de e-mail)
 │    ├── firestore/       # FirestoreHouseholdRepository + FirestoreMappers (offline-first)
 │    └── receipt/         # FiscalReceiptFetcher (download seguro de QR NFC-e/SAT)
 ├── domain/
 │    ├── ai/              # ReceiptAiModels + ReceiptAiResponseParser
 │    ├── calculator/      # Calculadoras puras (Balance, BestCard, InvoiceProjection, ConsumptionInsights)
 │    ├── model/           # Entidades puras (Account, CreditCard, Invoice, ScheduledBill, Goal, PersonalDebt, FiscalReceipt)
 │    └── parser/          # FiscalReceiptParser (NFC-e / SAT)
 ├── ui/
 │    ├── components/      # QuickAddSheet, ReceiptReviewSheet, AiAssistantSheet, CardTreeSelectSheet, BankBrand, etc.
 │    ├── screens/         # Auth, HomeOverview, Cards, Timeline, Debts, Bills, AnalyticsAndAccounts
 │    ├── LobsSplitRoot.kt
 │    └── LobsSplitViewModel.kt
 └── di/                   # Injeção de dependência (Hilt - FirebaseModule)
```

---

## 2. Modelo de Dados (Cloud Firestore + Storage)

Toda a estrutura fica isolada sob `households/{householdId}` (por padrão `default_couple`):

```text
households/{householdId}
 ├── settings (root doc)
 │    ├── memberUids: ["uid_conjuge_1", "uid_conjuge_2"]
 │    ├── memberEmails: ["conjuge1@exemplo.com", "conjuge2@exemplo.com"]
 │    ├── memberNames: { "uid_1": "Pessoa 1", "uid_2": "Pessoa 2" }
 │    └── currency: "BRL"
 │
 ├── accounts/{accountId}                   # Contas correntes, poupança, carteira
 │    ├── name: String                      # Ex: "Conta Corrente Principal"
 │    ├── institutionName: String           # Ex: "Banco X"
 │    ├── type: "CHECKING" | "SAVINGS" | "CASH"
 │    ├── ownerUid: String                  # Dono da conta (ou "SHARED")
 │    ├── balanceCents: Long                # Saldo real atual em centavos
 │    ├── includeInRealBalance: Boolean     # Default true
 │    ├── source: "MANUAL" | "PLUGGY"
 │    ├── pluggyItemId: String?             # ID da conexão no Meu Pluggy
 │    ├── pluggyAccountId: String?          # ID da conta na Pluggy
 │    ├── pluggyOwnerSlot: "CPF1" | "CPF2"? # Qual credencial usar no sync
 │    └── lastSyncedAt: Timestamp?
 │
 ├── creditCards/{cardId}                 # Cartões (ou fatura consolidada do banco)
 │    ├── name: String                      # Ex: "Cartão Principal"
 │    ├── institutionName: String           # Ex: "Banco X"
 │    ├── lastFourDigits: String?           # Ex: "1234"
 │    ├── subCards: List<Map>?              # Opcional: cartões adicionais/virtuais na mesma fatura
 │    ├── ownerUid: String
 │    ├── closingDay: Int                   # Dia de fechamento (1..31)
 │    ├── dueDay: Int                       # Dia de vencimento (1..31)
 │    ├── limitCents: Long                  # Limite total
 │    ├── currentInvoiceId: String?
 │    ├── source: "MANUAL" | "PLUGGY"
 │    ├── pluggyItemId: String?
 │    ├── pluggyAccountId: String?
 │    ├── pluggyOwnerSlot: "CPF1" | "CPF2"?
 │    ├── isActive: Boolean
 │    └── includeClosingDayAsOpen: Boolean?
 │
 ├── invoices/{invoiceId}                   # Faturas mensais por cartão (ex: "{cardId}_2026-12")
 │    ├── cardId: String
 │    ├── monthKey: String                  # "YYYY-MM" do vencimento
 │    ├── closingDate: Timestamp
 │    ├── dueDate: Timestamp                # Vencimento no Cronograma
 │    ├── totalCents: Long
 │    ├── status: "OPEN" | "CLOSED" | "PAID"
 │    ├── paidTransactionId: String?
 │    └── source: "CALCULATED" | "PLUGGY"
 │
 ├── scheduledBills/{billId}                # Boletos, contas fixas e receitas previstas
 │    ├── title: String
 │    ├── direction: "EXPENSE" | "INCOME"
 │    ├── amountCents: Long
 │    ├── dueDate: Timestamp
 │    ├── status: "PLANNED" | "PAID" | "RECONCILED" | "SKIPPED"
 │    ├── barcode: String?                  # Linha digitável
 │    ├── attachmentStoragePath: String?    # Caminho no Firebase Storage (PDF/foto do boleto)
 │    ├── accountId: String?
 │    ├── recurrenceRule: "NONE" | "MONTHLY" | "INSTALLMENT"
 │    ├── recurrenceGroupId: String?
 │    ├── installmentNumber: Int?
 │    ├── installmentTotal: Int?
 │    ├── tags: List<String>
 │    ├── createdByUid: String
 │    ├── paidAt: Timestamp?
 │    └── reconciledTransactionId: String?
 │
 ├── transactions/{txId}                    # Lançamentos reais (à vista ou no crédito)
 │    ├── title: String
 │    ├── direction: "EXPENSE" | "INCOME" | "TRANSFER"
 │    ├── paymentMethod: "DEBIT_PIX" | "CREDIT_CARD" | "CASH" | "BOLETO"
 │    ├── amountCents: Long
 │    ├── date: Timestamp
 │    ├── accountId: String?
 │    ├── cardId: String?
 │    ├── subCardLastFour: String?          # Identifica qual cartão adicional/virtual comprou
 │    ├── invoiceId: String?
 │    ├── scheduledBillId: String?
 │    ├── attachmentStoragePath: String?    # Comprovante no Firebase Storage
 │    ├── tags: List<String>
 │    ├── notes: String?
 │    ├── createdByUid: String
 │    ├── source: "MANUAL" | "PLUGGY" | "NOTIFICATION_AI"
 │    ├── pluggyTransactionId: String?      # Idempotência do Open Finance
 │    └── createdAt: Timestamp
 │
 ├── goals/{goalId}                         # Metas / Reservas do casal (fora do caixa gastável)
 │    ├── title: String                     # Ex: "Reserva de Emergência", "Viagem"
 │    ├── targetCents: Long
 │    ├── currentCents: Long                # Valor reservado separado do Saldo Real livre
 │    ├── linkedAccountId: String?          # Opcional: conta onde a reserva está guardada
 │    ├── deductFromFreeBalance: Boolean    # Se true, abate do Saldo Real Livre na Home
 │    ├── targetDate: Timestamp?
 │    └── isCompleted: Boolean
 │
 ├── debtPeople/{personId}                  # Pessoas vinculadas na aba Acertos
 │    ├── name: String
 │    ├── notes: String?
 │    ├── createdByUid: String
 │    └── createdAt: Timestamp
 │
 ├── personalDebts/{debtId}                 # Valores a receber ou pagar por pessoa (Acertos)
 │    ├── personName: String
 │    ├── title: String
 │    ├── direction: "RECEIVABLE" | "PAYABLE"
 │    ├── amountCents: Long
 │    ├── settledCents: Long
 │    ├── expectedDate: Timestamp?
 │    ├── status: "OPEN" | "SETTLED"
 │    ├── tags: List<String>
 │    ├── notes: String?
 │    ├── linkedTransactionId: String?
 │    ├── createdByUid: String
 │    └── createdAt: Timestamp
 │
 ├── fiscalReceipts/{receiptId}             # Cupons fiscais NFC-e / SAT escaneados ou extraídos
 │    ├── accessKey: String?
 │    ├── sourceType: "NFCE" | "SAT" | "MANUAL_LINK"
 │    ├── rawQrContent: String
 │    ├── merchantName: String
 │    ├── merchantCnpj: String?
 │    ├── issueDate: Timestamp
 │    ├── totalCents: Long
 │    ├── itemsCount: Int
 │    ├── items: List<Map>
 │    ├── linkedTransactionId: String?
 │    ├── tags: List<String>
 │    ├── createdByUid: String
 │    └── createdAt: Timestamp
 │
 └── syncStatus/{slot}                      # "CPF1" e "CPF2" (escrita exclusiva Admin SDK)
      ├── lastAttemptAt: Timestamp
      ├── lastSuccessAt: Timestamp?
      ├── status: "IDLE" | "SYNCING" | "SUCCESS" | "ERROR"
      ├── activeItemsCount: Int             # Monitora limite de 5 conexões por CPF
      └── errorMessage: String?
```

---

## 3. Regras de Cálculo Financeiro (Motor do App)

### 3.1 Saldo Real Bruto, Saldo Real Livre e Saldo Projetado
1. **Saldo Real Bruto (Contas):**
   $$\text{Saldo Real Bruto} = \sum \text{accounts.balanceCents} \quad (\text{includeInRealBalance} = \text{true})$$
2. **Saldo Real Livre (Disponível para o mês):**
   $$\text{Saldo Real Livre} = \text{Saldo Real Bruto} - \sum \text{goals.currentCents} \quad (\text{deductFromFreeBalance} = \text{true})$$
   - **Regra de ouro:** Uma transação com `paymentMethod == CREDIT_CARD` **NUNCA** altera `accounts.balanceCents`. Ela incrementa `invoices.totalCents` da fatura correspondente.
3. **Saldo Projetado até a data $D$ (Curva e Linha do Tempo):**
   $$\text{Saldo Projetado}(D) = \text{Saldo Real Livre} + \sum_{t \le D} \text{Receitas Previstas}(t) - \sum_{t \le D} \text{Boletos Pendentes}(t) - \sum_{t \le D} \text{Faturas Não Pagas}(t)$$
   - Somente itens `PLANNED` e faturas `OPEN`/`CLOSED` entram na projeção, evitando dupla contagem quando um boleto é pago.

### 3.2 Algoritmo de "Melhor Data de Compra"
Dado um cartão com `closingDay` ($F$) e `dueDay` ($V$), e uma data de referência `today`:
1. Se `today.dayOfMonth < closingDay`, a compra cai no fechamento **deste mês**; se `today.dayOfMonth >= closingDay`, cai no fechamento **do próximo mês**.
2. Se `dueDay > closingDay`, o vencimento ocorre no **mesmo mês** desse fechamento; se `dueDay <= closingDay`, ocorre no **mês seguinte**.
3. `daysUntilPayment = ChronoUnit.DAYS.between(today, targetDueDate)`.
4. **Semáforo:** `BEST_DAY` (0–4 dias após fechamento ou maior prazo >= 30d), `CLOSING_SOON` (`closingDate - today <= 3d`), `OPEN` (normal).
5. **Ranking:** Cartões ordenados por `daysUntilPayment` decrescente.

### 3.3 Projeção de Faturas Futuras (3–6 meses) e Gastos por Tag
- **Projeção de Faturas:** Soma todas as `invoices` futuras geradas por compras parceladas (`installments`) + média opcional ou valor fixo recorrente no cartão, agrupado por `monthKey`.
- **Gastos por Tag:** Agrega `transactions` (`direction == EXPENSE`, excluindo `TRANSFER` e pagamentos internos de fatura para não duplicar despesas do cartão) por tag, comparando mês atual vs. mês anterior.

---

## 4. Conciliação Bancária & Evitação de Duplicidade (Open Finance)

1. **Idempotência:** Toda transação Pluggy usa `pluggyTransactionId` para impedir importação repetida (`sync-pluggy/src/mapper.mjs`).
2. **Match com Boletos (`scheduledBills`):** Transações de saída em conta corrente buscam boletos `PLANNED` com valor próximo (±2% ou até R$ 1,00) dentro de `dueDate ± 5 dias`, vinculando `reconciledTransactionId` e mudando o boleto para `RECONCILED`.
3. **Transferências e Pagamento de Fatura:** Transferências entre contas próprias, internas e pagamentos de fatura são classificados como `direction = "TRANSFER"` para não inflarem despesas nem receitas nos gráficos por tag.

---

## 5. Segurança, Templates e Segredos

- **Templates de Regras (`firestore.rules.template` e `storage.rules.template`):** Versões públicas sem dados pessoais. O script `node scripts/setup-couple.mjs` gera os arquivos locais `firestore.rules`, `storage.rules` e `.firebaserc` (todos ignorados pelo `.gitignore`) travando leitura e escrita aos 2 e-mails verificados do casal:

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function isCoupleMember() {
      return request.auth != null
        && request.auth.token.email_verified == true
        && request.auth.token.email in [
          "conjuge1@exemplo.com",
          "conjuge2@exemplo.com"
        ];
    }

    match /households/{householdId}/{document=**} {
      allow read, write: if isCoupleMember();
    }
  }
}
```

- **Segredos Pluggy:** `PLUGGY_CPF1_CLIENT_ID`, `PLUGGY_CPF1_CLIENT_SECRET`, `PLUGGY_CPF2_CLIENT_ID`, `PLUGGY_CPF2_CLIENT_SECRET` e `FIREBASE_SERVICE_ACCOUNT_JSON` vivem **exclusivamente** nos GitHub Secrets (ou `.env` local ignorado pelo Git) para o sincronizador `sync-pluggy/`, ou no Google Cloud Secret Manager caso adote Cloud Functions. Nunca no código Android.
