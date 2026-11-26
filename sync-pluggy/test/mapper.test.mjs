import test from 'node:test';
import assert from 'node:assert/strict';
import {
  findMatchingPlannedBill,
  isInternalTransferTag,
  mapBankAccount,
  mapCreditCard,
  mapInvoiceFromBill,
  mapTransaction,
  toCents,
  toNonNegativeCents,
  toNoonUtcDate
} from '../src/mapper.mjs';

test('toCents e toNonNegativeCents convertem valores sem erro de ponto flutuante', () => {
  assert.equal(toCents(19.99), 1999);
  assert.equal(toCents(-150.55), -15055);
  assert.equal(toNonNegativeCents(-42.1), 4210);
});

test('mapBankAccount mapeia conta corrente e preserva includeInRealBalance existente', () => {
  const result = mapBankAccount(
    {
      id: 'acc-123',
      name: 'Conta C6',
      subtype: 'CHECKING_ACCOUNT',
      balance: 3450.75
    },
    {
      slot: 'CPF1',
      itemId: 'item-1',
      institutionName: 'C6 Bank',
      ownerUid: 'uid_member_1',
      existingAccount: { includeInRealBalance: false, ownerUid: 'uid_member_1' }
    }
  );

  assert.equal(result.docId, 'pluggy_acc-123');
  assert.equal(result.data.type, 'CHECKING');
  assert.equal(result.data.balanceCents, 345075);
  assert.equal(result.data.includeInRealBalance, false);
  assert.equal(result.data.source, 'PLUGGY');
  assert.equal(result.data.pluggyOwnerSlot, 'CPF1');
});

test('mapCreditCard usa closingDay/dueDay das faturas e preserva ajustes manuais existentes', () => {
  const bills = [
    { id: 'b1', dueDate: '2026-12-05', billClosingDate: '2026-11-25', totalAmount: 1850.4 }
  ];

  const firstSync = mapCreditCard(
    {
      id: 'card-1',
      name: 'C6 Carbon',
      number: '5555********1234',
      creditData: { creditLimit: 12000 }
    },
    bills,
    { slot: 'CPF1', itemId: 'item-1', institutionName: 'C6 Bank' }
  );

  assert.equal(firstSync.docId, 'pluggy_card-1');
  assert.equal(firstSync.data.lastFourDigits, '1234');
  assert.equal(firstSync.data.closingDay, 25);
  assert.equal(firstSync.data.dueDay, 5);
  assert.equal(firstSync.data.limitCents, 1200000);
  assert.equal(firstSync.data.currentInvoiceId, 'pluggy_card-1_2026-12');

  const secondSync = mapCreditCard(
    {
      id: 'card-1',
      name: 'C6 Carbon',
      number: '5555********1234',
      creditData: { creditLimit: 15000 }
    },
    bills,
    {
      slot: 'CPF1',
      itemId: 'item-1',
      institutionName: 'C6 Bank',
      existingCard: { closingDay: 24, dueDay: 4 }
    }
  );

  assert.equal(secondSync.data.closingDay, 24);
  assert.equal(secondSync.data.dueDay, 4);
  assert.equal(secondSync.data.limitCents, 1500000);
});

test('mapInvoiceFromBill marca faturas vencidas no passado como PAID, fechadas a vencer como CLOSED e futuras como OPEN', () => {
  const ref = new Date('2026-11-25T12:00:00Z');

  const pastDue = mapInvoiceFromBill(
    'pluggy_card-1',
    { dueDate: '2026-10-05', billClosingDate: '2026-09-25', totalAmount: 980.25 },
    null,
    ref
  );
  assert.equal(pastDue.data.status, 'PAID');

  const closedWaitingPayment = mapInvoiceFromBill(
    'pluggy_card-1',
    { dueDate: '2026-12-05', billClosingDate: '2026-11-25', totalAmount: 1200.0 },
    null,
    ref
  );
  assert.equal(closedWaitingPayment.data.status, 'CLOSED');

  const openFuture = mapInvoiceFromBill(
    'pluggy_card-1',
    { dueDate: '2027-01-05', billClosingDate: '2026-12-25', totalAmount: 450.0 },
    null,
    ref
  );
  assert.equal(openFuture.data.status, 'OPEN');

  const preservedPaid = mapInvoiceFromBill(
    'pluggy_card-1',
    { dueDate: '2026-12-05', billClosingDate: '2026-11-25', totalAmount: 980.25 },
    { status: 'PAID', paidTransactionId: 'tx_1' },
    ref
  );
  assert.equal(preservedPaid.docId, 'pluggy_card-1_2026-12');
  assert.equal(preservedPaid.data.monthKey, '2026-12');
  assert.equal(preservedPaid.data.totalCents, 98025);
  assert.equal(preservedPaid.data.status, 'PAID');
  assert.equal(preservedPaid.data.paidTransactionId, 'tx_1');
});

test('mapTransaction gera ID idempotente e extrai ultimos 4 digitos no credito', () => {
  const mapped = mapTransaction(
    {
      id: 'tx-999',
      description: 'SUPERMERCADO ZONA SUL',
      type: 'DEBIT',
      amount: -245.8,
      date: '2026-11-24T15:00:00Z',
      category: 'Supermercado',
      creditCardMetadata: { cardNumber: '4444' }
    },
    'CREDIT',
    'pluggy_card-1',
    {}
  );

  assert.equal(mapped.docId, 'pluggy_tx-999');
  assert.equal(mapped.data.direction, 'EXPENSE');
  assert.equal(mapped.data.paymentMethod, 'CREDIT_CARD');
  assert.equal(mapped.data.amountCents, 24580);
  assert.equal(mapped.data.cardId, 'pluggy_card-1');
  assert.equal(mapped.data.accountId, null);
  assert.equal(mapped.data.subCardLastFour, '4444');
  assert.deepEqual(mapped.data.tags, ['Supermercado']);
});

test('findMatchingPlannedBill concilia boleto dentro da janela de 5 dias e tolerancia de 2%', () => {
  const plannedBills = [
    {
      id: 'bill_luz',
      title: 'Enel Luz',
      direction: 'EXPENSE',
      status: 'PLANNED',
      amountCents: 20000,
      dueDate: toNoonUtcDate('2026-11-20')
    },
    {
      id: 'bill_aluguel',
      title: 'Aluguel',
      direction: 'EXPENSE',
      status: 'PLANNED',
      amountCents: 220000,
      dueDate: toNoonUtcDate('2026-11-10')
    }
  ];

  const matched = findMatchingPlannedBill(
    {
      direction: 'EXPENSE',
      paymentMethod: 'BOLETO',
      amountCents: 20300, // +1.5% (juros)
      date: toNoonUtcDate('2026-11-23') // +3 dias
    },
    plannedBills
  );
  assert.equal(matched?.id, 'bill_luz');

  const notMatchedCredit = findMatchingPlannedBill(
    {
      direction: 'EXPENSE',
      paymentMethod: 'CREDIT_CARD',
      amountCents: 20000,
      date: toNoonUtcDate('2026-11-20')
    },
    plannedBills
  );
  assert.equal(notMatchedCredit, null);
});

test('mapTransaction classifica transferencias proprias, internas e pagamento de fatura como TRANSFER', () => {
  const cases = [
    { id: 't1', category: 'Same person transfer', type: 'DEBIT', amount: -500 },
    { id: 't2', category: 'Same person transfer', type: 'CREDIT', amount: 500 },
    { id: 't3', category: 'Transfer - Internal', type: 'DEBIT', amount: -300 },
    { id: 't4', category: 'Transfer - Internal', type: 'CREDIT', amount: 300 },
    { id: 't5', category: 'Credit card payment', type: 'DEBIT', amount: -1200 },
    { id: 't6', category: 'Credit card payment', type: 'CREDIT', amount: 1200 }
  ];

  for (const rawTx of cases) {
    const mapped = mapTransaction(
      {
        id: rawTx.id,
        description: rawTx.category,
        type: rawTx.type,
        amount: rawTx.amount,
        date: '2026-11-24T12:00:00Z',
        category: rawTx.category
      },
      'BANK',
      'pluggy_acc-1',
      {}
    );
    assert.equal(mapped.data.direction, 'TRANSFER', `Expected TRANSFER for ${rawTx.category} (${rawTx.type})`);
    assert.equal(isInternalTransferTag(mapped.data.tags[0]), true);
  }
});
