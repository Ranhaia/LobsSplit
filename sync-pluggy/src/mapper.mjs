/**
 * Funções puras de mapeamento Pluggy -> LobsSplit (Firestore) e conciliação de boletos.
 * Mantém valores monetários estritamente em centavos inteiros (Math.round).
 */

export function toCents(amount) {
  if (typeof amount !== 'number' || Number.isNaN(amount)) return 0;
  return Math.round(amount * 100);
}

export function toNonNegativeCents(amount) {
  return Math.max(0, Math.round(Math.abs(Number(amount) || 0) * 100));
}

/**
 * Converte data ISO ("YYYY-MM-DD" ou ISO datetime) para Date às 12:00 UTC,
 * evitando deslocamento de dia por fuso horário (-03:00 vs UTC).
 */
export function toNoonUtcDate(isoDateInput, fallbackDate = new Date()) {
  if (!isoDateInput) {
    const d = new Date(fallbackDate);
    return new Date(Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate(), 12, 0, 0));
  }
  const str = String(isoDateInput).slice(0, 10);
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(str);
  if (!match) {
    const parsed = new Date(isoDateInput);
    if (Number.isNaN(parsed.getTime())) {
      return toNoonUtcDate(null, fallbackDate);
    }
    return new Date(
      Date.UTC(parsed.getUTCFullYear(), parsed.getUTCMonth(), parsed.getUTCDate(), 12, 0, 0)
    );
  }
  const [, y, m, d] = match;
  return new Date(Date.UTC(Number(y), Number(m) - 1, Number(d), 12, 0, 0));
}

export function extractDayOfMonth(isoDateInput) {
  if (!isoDateInput) return null;
  const match = /^\d{4}-\d{2}-(\d{2})/.exec(String(isoDateInput));
  if (!match) return null;
  const day = Number(match[1]);
  return day >= 1 && day <= 31 ? day : null;
}

export function toMonthKey(dateObj) {
  const y = dateObj.getUTCFullYear();
  const m = String(dateObj.getUTCMonth() + 1).padStart(2, '0');
  return `${y}-${m}`;
}

export function normalizeDocIdSegment(rawId) {
  return String(rawId || '')
    .replace(/[^a-zA-Z0-9_-]/g, '_')
    .slice(0, 100);
}

export function mapAccountType(pluggySubtype) {
  const upper = String(pluggySubtype || '').toUpperCase();
  if (upper.includes('SAVING')) return 'SAVINGS';
  if (upper.includes('CASH')) return 'CASH';
  return 'CHECKING';
}

export function extractLastFourDigits(rawNumber) {
  const digits = String(rawNumber || '').replace(/\D/g, '');
  if (digits.length < 4) return null;
  return digits.slice(-4);
}

export function mapBankAccount(pluggyAccount, context) {
  const docId = `pluggy_${normalizeDocIdSegment(pluggyAccount.id)}`;
  const existing = context.existingAccount || null;

  return {
    docId,
    data: {
      name: String(pluggyAccount.name || context.institutionName || 'Conta Bancária').trim().slice(0, 80),
      institutionName: String(context.institutionName || 'Instituição').trim().slice(0, 80),
      type: mapAccountType(pluggyAccount.subtype),
      ownerUid: existing?.ownerUid || context.ownerUid || context.slot,
      balanceCents: toCents(Number(pluggyAccount.balance || 0)),
      includeInRealBalance: existing?.includeInRealBalance ?? true,
      source: 'PLUGGY',
      pluggyItemId: String(context.itemId),
      pluggyAccountId: String(pluggyAccount.id),
      pluggyOwnerSlot: context.slot,
      lastSyncedAt: context.syncedAt || new Date()
    }
  };
}

export function mapCreditCard(pluggyAccount, bills, context) {
  const docId = `pluggy_${normalizeDocIdSegment(pluggyAccount.id)}`;
  const existing = context.existingCard || null;
  const creditData = pluggyAccount.creditData || {};

  const sortedBills = [...(bills || [])].sort((a, b) =>
    String(b.dueDate || '').localeCompare(String(a.dueDate || ''))
  );
  const latestBill = sortedBills[0] || null;

  const detectedClosingDay =
    extractDayOfMonth(latestBill?.billClosingDate) ||
    extractDayOfMonth(creditData.balanceCloseDate) ||
    20;
  const detectedDueDay =
    extractDayOfMonth(latestBill?.dueDate) ||
    extractDayOfMonth(creditData.balanceDueDate) ||
    5;

  const closingDay = existing?.closingDay || detectedClosingDay;
  const dueDay = existing?.dueDay || detectedDueDay;

  const limitRaw =
    creditData.creditLimit ??
    ((Number(creditData.availableCreditLimit || 0) + Math.abs(Number(pluggyAccount.balance || 0))) || 0);

  let currentInvoiceId = existing?.currentInvoiceId || null;
  if (latestBill?.dueDate) {
    const dueDateObj = toNoonUtcDate(latestBill.dueDate);
    currentInvoiceId = `${docId}_${toMonthKey(dueDateObj)}`;
  }

  return {
    docId,
    data: {
      name: existing?.name || String(pluggyAccount.name || context.institutionName || 'Cartão de Crédito').trim().slice(0, 80),
      institutionName: existing?.institutionName || String(context.institutionName || 'Instituição').trim().slice(0, 80),
      lastFourDigits: extractLastFourDigits(pluggyAccount.number) || existing?.lastFourDigits || null,
      ...(existing?.subCards ? { subCards: existing.subCards } : {}),
      ownerUid: existing?.ownerUid || context.ownerUid || context.slot,
      closingDay,
      dueDay,
      limitCents: toNonNegativeCents(limitRaw),
      currentInvoiceId,
      source: 'PLUGGY',
      pluggyItemId: String(context.itemId),
      pluggyAccountId: String(pluggyAccount.id),
      pluggyOwnerSlot: context.slot,
      isActive: existing?.isActive ?? true
    }
  };
}

export function mapInvoiceFromBill(cardDocId, bill, existingInvoice = null, referenceDate = new Date()) {
  const dueDate = toNoonUtcDate(bill.dueDate, referenceDate);
  const monthKey = toMonthKey(dueDate);
  const docId = `${cardDocId}_${monthKey}`;

  const closingDate = bill.billClosingDate
    ? toNoonUtcDate(bill.billClosingDate, dueDate)
    : new Date(dueDate.getTime() - 10 * 86_400_000);

  let status = existingInvoice?.status || null;
  if (status !== 'PAID') {
    const refNoon = toNoonUtcDate(null, referenceDate);
    if (dueDate.getTime() < refNoon.getTime()) {
      status = 'PAID';
    } else if (closingDate.getTime() <= refNoon.getTime()) {
      status = 'CLOSED';
    } else {
      status = 'OPEN';
    }
  }

  return {
    docId,
    data: {
      cardId: cardDocId,
      monthKey,
      closingDate,
      dueDate,
      totalCents: toNonNegativeCents(bill.totalAmount ?? 0),
      status,
      paidTransactionId: existingInvoice?.paidTransactionId || null,
      source: 'PLUGGY'
    }
  };
}

const PLUGGY_CATEGORY_PT_BR = {
  'groceries': 'Mercado',
  'same person transfer': 'Transferência própria',
  'same person transfer - cash': 'Transferência própria',
  'proceeds interests and dividends': 'Rendimentos e dividendos',
  'shopping': 'Compras',
  'pharmacy': 'Farmácia',
  'transfer - pix': 'Pix',
  'taxi and ride-hailing': 'Transporte por app',
  'electronics': 'Eletrônicos',
  'eating out': 'Restaurantes',
  'food delivery': 'Delivery',
  'transfer - internal': 'Transferência interna',
  'services': 'Serviços',
  'transfers': 'Transferências',
  'digital services': 'Serviços digitais',
  'credit card payment': 'Pagamento de fatura',
  'clothing': 'Vestuário',
  'telecommunications': 'Telecomunicações',
  'online shopping': 'Compras online',
  'investments': 'Investimentos',
  'houseware': 'Casa e utilidades',
  'school': 'Escola',
  'healthcare': 'Saúde',
  'utilities': 'Contas de casa',
  'housing': 'Moradia',
  'public transportation': 'Transporte público',
  'credit card fees': 'Tarifas de cartão',
  'electricity': 'Energia elétrica',
  'cashback': 'Cashback',
  'cinema, theater and concerts': 'Lazer e eventos',
  'mileage programs': 'Milhas',
  'office supplies': 'Papelaria',
  'tolls and in vehicle payment': 'Pedágio e tag',
  'tax on financial operations': 'IOF e impostos',
  'gas': 'Gás',
  'bookstore': 'Livraria',
  'gas stations': 'Combustível',
  'pension': 'Previdência',
  'transfer - ted': 'TED',
  'internet': 'Internet',
  'vehicle maintenance': 'Manutenção de veículo',
  'non-recurring income': 'Receita avulsa',
  'transportation': 'Transporte',
  'education': 'Educação',
  'parking': 'Estacionamento',
  'airport and airlines': 'Passagens aéreas',
  'insurance': 'Seguros',
  'accomodation': 'Hospedagem',
  'accommodation': 'Hospedagem',
  'transfer - bank slip': 'Boleto'
};

const INTERNAL_TRANSFER_TAGS = new Set([
  'Transferência própria',
  'Transferência interna',
  'Pagamento de fatura'
]);

export function translatePluggyCategory(rawCategory) {
  const cleaned = String(rawCategory || '').trim();
  if (!cleaned) return null;
  const mapped = PLUGGY_CATEGORY_PT_BR[cleaned.toLowerCase()];
  return (mapped || cleaned).slice(0, 32);
}

export function isInternalTransferTag(tag) {
  return INTERNAL_TRANSFER_TAGS.has(String(tag || '').trim());
}

export function mapTransaction(pluggyTx, accountKind, targetDocId, context) {
  const docId = `pluggy_${normalizeDocIdSegment(pluggyTx.id)}`;
  const existing = context.existingTx || null;
  const amountCents = toNonNegativeCents(pluggyTx.amount);

  const rawTags = [];
  const translated = pluggyTx.category ? translatePluggyCategory(pluggyTx.category) : null;
  if (translated) rawTags.push(translated);
  const tags = rawTags.filter(Boolean).slice(0, 15);

  const txTypeUpper = String(pluggyTx.type || '').toUpperCase();
  let direction = 'EXPENSE';
  if (txTypeUpper === 'CREDIT' || (txTypeUpper === '' && Number(pluggyTx.amount) > 0)) {
    direction = accountKind === 'CREDIT' ? 'TRANSFER' : 'INCOME';
  }
  if (isInternalTransferTag(translated)) {
    direction = 'TRANSFER';
  }

  const paymentMethod =
    accountKind === 'CREDIT'
      ? 'CREDIT_CARD'
      : String(pluggyTx.paymentData?.paymentMethod || '').toUpperCase().includes('BOLETO')
        ? 'BOLETO'
        : 'DEBIT_PIX';

  const subCardLastFour =
    accountKind === 'CREDIT'
      ? extractLastFourDigits(pluggyTx.creditCardMetadata?.cardNumber)
      : null;

  return {
    docId,
    data: {
      title: String(pluggyTx.description || pluggyTx.descriptionRaw || 'Movimentação').trim().slice(0, 120) || 'Movimentação',
      direction,
      paymentMethod,
      amountCents,
      date: toNoonUtcDate(pluggyTx.date),
      accountId: accountKind === 'CREDIT' ? null : targetDocId,
      cardId: accountKind === 'CREDIT' ? targetDocId : null,
      subCardLastFour,
      invoiceId: existing?.invoiceId || null,
      scheduledBillId: existing?.scheduledBillId || null,
      tags: existing?.tags?.length ? existing.tags : tags,
      notes: existing?.notes || null,
      createdByUid: existing?.createdByUid || 'PLUGGY_SYNC',
      source: 'PLUGGY',
      pluggyTransactionId: String(pluggyTx.id),
      createdAt: existing?.createdAt || new Date()
    }
  };
}

/**
 * Concilia saída em conta corrente com boletos/despesas previstas (status == PLANNED):
 * - Mesma direção (EXPENSE)
 * - Diferença de valor <= 2% (ou <= 100 centavos)
 * - Data dentro da janela [dueDate - 5 dias, dueDate + 5 dias]
 */
export function findMatchingPlannedBill(mappedTxData, plannedBills) {
  if (mappedTxData.direction !== 'EXPENSE' || mappedTxData.paymentMethod === 'CREDIT_CARD') {
    return null;
  }

  const txTime = mappedTxData.date.getTime();
  const maxDaysMs = 5 * 86_400_000;
  const txAmount = mappedTxData.amountCents;

  let bestMatch = null;
  let bestScore = Number.POSITIVE_INFINITY;

  for (const bill of plannedBills || []) {
    if (bill.status !== 'PLANNED' || bill.direction !== 'EXPENSE') continue;
    const dueTime = bill.dueDate instanceof Date ? bill.dueDate.getTime() : toNoonUtcDate(bill.dueDate).getTime();
    const daysDiffMs = Math.abs(txTime - dueTime);
    if (daysDiffMs > maxDaysMs) continue;

    const amountDiff = Math.abs(txAmount - bill.amountCents);
    const tolerance = Math.max(100, Math.round(bill.amountCents * 0.02));
    if (amountDiff > tolerance) continue;

    const score = amountDiff * 100 + daysDiffMs / 86_400_000;
    if (score < bestScore) {
      bestScore = score;
      bestMatch = bill;
    }
  }

  return bestMatch;
}
