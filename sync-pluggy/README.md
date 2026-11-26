# Sincronizador Diário Meu Pluggy → LobsSplit (Sem Plano Blaze)

Este módulo sincroniza automaticamente contas, saldos, cartões, faturas e transações do **Meu Pluggy (Open Finance)** para o **Cloud Firestore** do seu projeto Firebase uma vez por dia via **GitHub Actions** (custo R$ 0,00).

> [!IMPORTANT]
> **Para usar com seus dados reais**, mantenha o seu repositório clonado/criado a partir deste template como **PRIVADO** no GitHub e configure os segredos exclusivamente em **GitHub Secrets** (ou em `.env` local, que é ignorado pelo `.gitignore`).

---

## 1. Conectar os bancos no Meu Pluggy (Uso Pessoal Gratuito)
1. **Cônjuge 1 (`CPF1`):**
   - Crie uma conta em [meu.pluggy.ai](https://meu.pluggy.ai/) e conecte até **5 bancos** via fluxo oficial do Open Finance.
   - Anote o `itemId` de cada banco conectado (visível no Meu Pluggy / Dashboard).
   - No [dashboard.pluggy.ai](https://dashboard.pluggy.ai/), gere seu `Client ID` e `Client Secret` vinculados à conta do Meu Pluggy.
2. **Cônjuge 2 (`CPF2` — opcional):**
   - Mesmo processo no segundo CPF (mais até **5 bancos** gratuitos).

---

## 2. Gerar a chave de serviço do Firebase
1. No [Console do Firebase (`SEU_FIREBASE_PROJECT_ID`)](https://console.firebase.google.com/project/SEU_FIREBASE_PROJECT_ID/settings/serviceaccounts/adminsdk), abra **Configurações do projeto → Contas de serviço**.
2. Clique em **Gerar nova chave privada** para baixar o JSON da conta de serviço.

---

## 3. Configurar Secrets e Variable no GitHub (Repositório Privado)
No seu repositório **privado** do GitHub, vá em **Settings → Secrets and variables → Actions**:

### A) Variável (`Variables`) para ativar o agendamento diário
Por segurança, o cron diário vem desativado no template público. Para ativá-lo no seu repositório:
- Adicione a variable `ENABLE_PLUGGY_SYNC` com valor `true`.
- Opcionalmente, defina `LOBSSPLIT_HOUSEHOLD_ID` (padrão `default_couple`) e `PLUGGY_LOOKBACK_DAYS` (padrão `95`).

### B) Segredos (`Secrets`)

| Secret | Obrigatório? | Valor |
| :--- | :--- | :--- |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | **Sim** | Conteúdo completo do arquivo JSON gerado no passo 2 |
| `PLUGGY_CPF1_CLIENT_ID` | **Sim** | Client ID do Dashboard da Pluggy (CPF 1) |
| `PLUGGY_CPF1_CLIENT_SECRET` | **Sim** | Client Secret do Dashboard da Pluggy (CPF 1) |
| `PLUGGY_CPF1_ITEM_IDS` | **Sim** | IDs dos bancos conectados no CPF 1 separados por vírgula (`id1,id2`) |
| `PLUGGY_CPF1_OWNER_UID` | Opcional | UID do Firebase Auth ou nome curto (ex.: `Pessoa1`) |
| `PLUGGY_CPF2_CLIENT_ID` | Opcional | Client ID da Pluggy (CPF 2) |
| `PLUGGY_CPF2_CLIENT_SECRET` | Opcional | Client Secret da Pluggy (CPF 2) |
| `PLUGGY_CPF2_ITEM_IDS` | Opcional | IDs dos bancos conectados no CPF 2 separados por vírgula |
| `PLUGGY_CPF2_OWNER_UID` | Opcional | UID do Firebase Auth ou nome curto (ex.: `Pessoa2`) |

Depois de salvar os Secrets, clique em **Actions → Sync Meu Pluggy (Diário) → Run workflow** para rodar a primeira sincronização na hora (além da execução automática diária às 06:00 BRT quando `ENABLE_PLUGGY_SYNC=true`).

---

## 4. Execução local (Opcional)
```bash
cd sync-pluggy
npm install
cp .env.example .env
# Salve sua chave como sync-pluggy/service-account.json e preencha o .env
npm test
npm run sync
```
