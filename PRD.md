# PRD — LobsSplit (Controle Financeiro Conjunto do Casal)

> **Versão:** 1.1 (Consolidado com R.DS, ExpenseFlow, Gráficos, Alertas, Widget e Metas)  
> **Público-alvo:** Uso privado/pessoal — 1 casal (2 pessoas, ambos com Android)  
> **Stack Principal:** Android Nativo (Kotlin + Jetpack Compose + Material 3, arquitetura enxuta inspirada no **ExpenseFlow** + visual portado do **`R.DS`**) · Firebase (Auth, Firestore, Storage, Cloud Functions, App Check, AI Logic) · Open Finance via Meu Pluggy (Fase 2)

---

## 1. Visão do Produto e Problema Resolvido

### O Problema
Casais que dividem despesas de forma flexível — sem uma regra fixa de "50/50" — enfrentam três dores principais ao usar apps tradicionais:
1. **Falsa sensação de dinheiro em conta:** Misturar saldo de conta corrente com gastos no cartão de crédito (ou dinheiro reservado em metas) mascara quanto dinheiro realmente está livre no mês.
2. **Falta de previsibilidade (Cronograma):** Apps bancários e o próprio Open Finance mostram apenas o *passado* (o que já saiu da conta), mas não respondem à pergunta central do casal: *"Com os boletos, faturas e salários previstos até o fim do mês, quanto vai sobrar ou faltar dia a dia?"*
3. **Escolha errada do cartão de crédito:** Ter múltiplos cartões (em bancos diferentes) torna difícil lembrar qual cartão acabou de fechar a fatura e oferece mais dias até o pagamento.

### A Solução (Proposta de Valor)
O **LobsSplit** é um aplicativo Android nativo e privado para o casal gerenciar o **fluxo de caixa conjunto em tempo real**, combinando:
- **Cronograma Financeiro (Previsto vs. Realizado):** Visão dia a dia do que entra e o que sai das contas de ambos, com curva visual de saldo projetado.
- **Gestão de Boletos e Contas a Pagar:** Cadastro conjunto, recorrência, código de barras, anexo de PDF/foto e alertas locais de vencimento.
- **Separação estrita entre Saldo Real, Reservas e Crédito:** Saldo livre em conta corrente separado das faturas de cartão e das metas/reservas do casal.
- **Inteligência de Cartões:** Indicação automática do **"Melhor Cartão para Comprar Hoje"** e projeção de faturas futuras (3–6 meses).
- **Integração Bancária Confiável:** Conexão oficial via Open Finance (**Meu Pluggy** gratuito para uso pessoal: até 5 instituições por CPF = até 10 instituições no total do casal).

---

## 2. Personas e Premissas de Uso

| Persona | Perfil | Necessidades Principais |
| :--- | :--- | :--- |
| **Cônjuge 1 (Android)** | Organizador financeiro / tech-friendly | Configurar conexões bancárias (CPF 1), acompanhar curva de saldo projetado do mês, validar conciliação e gerenciar metas. |
| **Cônjuge 2 (Android)** | Uso ágil no dia a dia | Lançar gasto ou boleto em segundos (ou pelo Widget), consultar rapidamente se pode gastar e saber qual cartão usar hoje. |

**Premissas:**
- Login individual (contas Google/Firebase distintas), compartilhando a **mesma estrutura familiar (`household`)**.
- **Divisão variada:** Sem fórmula fixa de rateio. O foco é visibilidade conjunta (quem lançou, de qual conta/cartão saiu e tags livres como `Casa`, `Mercado`, `Filhos`, `Individual`).
- **Base enxuta:** Partir de uma estrutura limpa inspirada no **ExpenseFlow** (Clean Architecture + Kotlin + Jetpack Compose + Material 3), aplicando integralmente o Design System **`R.DS`**.

---

## 3. Escopo Funcional do Produto

### Módulo 1 — Cronograma Financeiro & Curva de Caixa (Home)
- **Header de Saldo Duplo:**
  - **Saldo Real Livre (Hoje):** Soma dos saldos das contas correntes/poupança marcadas para caixa diário, descontando valores explicitamente alocados em **Metas/Reservas** (quando aplicável). Compras no crédito **não** reduzem este número na hora.
  - **Saldo Projetado (Fim do Mês / Data-alvo):** `Saldo Real + Receitas Previstas - Boletos Pendentes - Faturas a Vencer`.
- **Gráfico 1 — Curva de Saldo Projetado (Mês):** Gráfico de linha/área dia a dia destacando visualmente se algum dia do mês projeta saldo negativo antes mesmo de acontecer.
- **Linha do Tempo do Mês:** Lista cronológica agrupada por dia mostrando entradas previstas/realizadas, boletos, vencimentos de faturas e saldo projetado acumulado ao final de cada dia.
- **Busca & Filtros rápidos:** Tudo · Só Pendentes · Só Entradas · Por Pessoa · Por Conta/Cartão · Busca por texto/tag/período.

### Módulo 2 — Boletos, Contas a Pagar & Anexos
- Cadastro de compromissos futuros com: descrição, valor (fixo ou estimado), data de vencimento, tag, conta pagadora prevista e código de barras (botão de **copiar com 1 toque**).
- **Anexo de Comprovante / PDF do Boleto:** Upload opcional de PDF ou foto da conta/comprovante no Firebase Storage para consulta rápida pelo casal.
- **Recorrência e Parcelamento:** Contas mensais fixas (Aluguel, Internet, Escola) e parcelas (`3/10`) gerando automaticamente os próximos meses.
- **Estados:** `PLANNED` (Previsto), `DUE_TODAY` (Vencendo Hoje), `OVERDUE` (Atrasado), `PAID` / `RECONCILED` (Pago ou conciliado com extrato real).
- **Conciliação Anti-Duplicidade:** Quando o pagamento cai no extrato, o boleto é vinculado à transação real e marcado como `RECONCILED`.

### Módulo 3 — Cartões de Crédito, Melhor Data & Projeção
- Cadastro de cartões (incluindo suporte a múltiplos cartões virtuais/adicionais sob a mesma fatura, ex.: 4 cartões do C6 identificados pelos últimos 4 dígitos).
- Configuração de **dia de fechamento (`closingDay`)**, **dia de vencimento (`dueDay`)**, limite total e titular.
- **Regra contábil:** Compras no crédito vão direto para a **fatura** do ciclo correspondente e **não** afetam o Saldo Real imediato.
- **Destaque "Melhor Cartão Hoje":** Ranking automático pelo maior prazo (`daysUntilPayment`) + Semáforo (`BEST_DAY`, `OPEN`, `CLOSING_SOON ≤ 3d`, `CLOSED`).
- **Gráfico 2 — Projeção de Faturas (Próximos 3–6 meses):** Barras mensais mostrando o valor já comprometido em parcelas por cartão para os próximos meses.

### Módulo 4 — Lançamento Rápido Conjunto
- Botão flutuante (`+`) + atalho direto do Widget Android:
  - **Despesa (à vista / Pix / Débito)** · **Crédito** · **Boleto** · **Receita**.
  - Foco em **< 10 segundos**: teclado numérico imediato, descrição, data, Conta/Cartão (sugerindo o Melhor Cartão quando Crédito), tags livres, anexo opcional e autor automático.

### Módulo 5 — Análises, Metas/Reservas & Busca Histórica
- **Gráfico 3 — Gastos por Tag / Categoria:** Barras horizontais ordenadas comparando o mês atual com o mês anterior ou média.
- **Metas / Reservas do Casal:** Caixinhas compartilhadas (ex.: *Reserva de Emergência*, *Viagem*, *IPVA*) para separar dinheiro guardado do Saldo Real gastável do mês.
- **Busca e Histórico Completo:** Pesquisar qualquer lançamento passado por estabelecimento, tag, valor ou intervalo de datas (ex.: *"quanto gastamos de mercado nos últimos 3 meses?"*).

### Módulo 6 — Alertas Locais & Widget Android
- **Alertas / Notificações Locais (WorkManager):** Lembretes configuráveis sem depender de servidor caro — ex.: *"Boleto de Energia vence amanhã"* e *"Fatura do C6 fecha em 2 dias"*.
- **Widget na Tela Inicial (Jetpack Glance):** Exibe **Saldo Real Hoje**, **próximo boleto a vencer**, **Melhor Cartão Hoje** e botão `+` para lançamento instantâneo.

### Módulo 7 — Contas & Open Finance (Meu Pluggy — Fase 2)
- Visão unificada das contas bancárias dos 2 CPFs (até 5 instituições gratuitas por CPF = 10 no casal; 1 conexão por banco cobre conta corrente + todos os cartões daquele banco).
- Exibição de última sincronização, status do consentimento Open Finance e botão de sincronização manual.

---

## 4. Roadmap em 3 Fases

| Fase | Escopo | Ferramenta / Base | Critério de Pronto |
| :--- | :--- | :--- | :--- |
| **Fase 1 — Núcleo Android + Visual R.DS** | Auth (whitelist 2 e-mails), Firestore em tempo real, Cronograma + Curva de Saldo, Boletos + Anexos, Cartões + Melhor Data + Projeção Faturas, Metas, Busca, Gastos por Tag, Alertas WorkManager e Widget Glance. | Google AI Studio / Android Studio (estrutura enxuta inspirada no **ExpenseFlow** + tema **`R.DS`**) | Casal instala nos 2 Androids (Personal Play Library ou ADB) e gerencia 100% do mês com previsibilidade e gráficos. |
| **Fase 2 — Integração Bancária (Meu Pluggy)** | Cloud Functions + Secret Manager conectando as 2 contas do Meu Pluggy (CPF 1 e CPF 2), ingestão automática de saldos/transações/faturas e conciliação automática com boletos previstos. | Firebase Cloud Functions (TypeScript) + Pluggy API + Webhooks | Bancos conectados alimentam saldos e extratos automaticamente sem chaves no APK. |
| **Fase 3 — Automação em Tempo Real (Opcional)** | Captura de notificações Android (`NotificationListenerService`) + Gemini (Firebase AI Logic) sugerindo lançamentos no instante da compra. | Android `NotificationListenerService` + Firebase AI Logic | Notificação bancária vira confirmação com 1 toque para aprovar e taggear o gasto. |

---

## 5. Requisitos Não-Funcionais e Restrições

1. **Segurança e Privacidade:** Whitelist estrita de 2 e-mails verificados nas Firestore e Storage Security Rules; zero segredos da Pluggy no APK; Firebase App Check ativo.
2. **Offline-First & Tempo Real:** Persistência local do Firestore habilitada.
3. **Precisão Monetária:** Todos os valores em centavos (`Long`), nunca `Double`/`Float`.
4. **Fidelidade Visual (`R.DS`):** Tokens de cor, raios, bordas e escala tipográfica especificados em [`DESIGN_SYSTEM.md`](./DESIGN_SYSTEM.md), com suporte nativo a Light e Dark mode e números tabulares (`tnum`).
