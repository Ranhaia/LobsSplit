import { existsSync, readFileSync } from 'node:fs';
import { initializeApp, cert } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import { PluggyClient } from './pluggyClient.mjs';
import {
  findMatchingPlannedBill,
  mapBankAccount,
  mapCreditCard,
  mapInvoiceFromBill,
  mapTransaction
} from './mapper.mjs';

function loadLocalEnv() {
  const envUrl = new URL('../.env', import.meta.url);
  if (!existsSync(envUrl)) return;
  const lines = readFileSync(envUrl, 'utf8').split(/\r?\n/);
  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line || line.startsWith('#')) continue;
    const eqIndex = line.indexOf('=');
    if (eqIndex <= 0) continue;
    const key = line.slice(0, eqIndex).trim();
    let val = line.slice(eqIndex + 1).trim();
    if (
      (val.startsWith('"') && val.endsWith('"')) ||
      (val.startsWith("'") && val.endsWith("'"))
    ) {
      val = val.slice(1, -1);
    }
    if (!process.env[key]) {
      process.env[key] = val;
    }
  }
}

loadLocalEnv();

const HOUSEHOLD_ID = process.env.LOBSSPLIT_HOUSEHOLD_ID || 'default_couple';
const LOOKBACK_DAYS = Number(process.env.PLUGGY_LOOKBACK_DAYS || 95);

function initFirestore() {
  let rawJson = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
  if (!rawJson) {
    const customPath = process.env.FIREBASE_SERVICE_ACCOUNT_PATH;
    const defaultUrl = new URL('../service-account.json', import.meta.url);
    if (customPath && existsSync(customPath)) {
      rawJson = readFileSync(customPath, 'utf8');
    } else if (existsSync(defaultUrl)) {
      rawJson = readFileSync(defaultUrl, 'utf8');
    }
  }
  if (!rawJson) {
    throw new Error(
      'Credencial Firebase ausente: defina FIREBASE_SERVICE_ACCOUNT_JSON ou salve sync-pluggy/service-account.json.'
    );
  }
  const serviceAccount = JSON.parse(rawJson);
  const app = initializeApp({
    credential: cert(serviceAccount)
  });
  return getFirestore(app);
}

function parseItemIds(raw) {
  return String(raw || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
}

function daysAgoIso(days) {
  const d = new Date(Date.now() - days * 86_400_000);
  return d.toISOString().slice(0, 10);
}

function toFirestoreTimestamps(obj) {
  const out = {};
  for (const [k, v] of Object.entries(obj)) {
    if (v instanceof Date) {
      out[k] = Timestamp.fromDate(v);
    } else {
      out[k] = v;
    }
  }
  return out;
}

function createBatchWriter(db, maxOpsPerBatch = 400) {
  let batch = db.batch();
  let count = 0;

  async function flushIfFull() {
    if (count >= maxOpsPerBatch) {
      await batch.commit();
      batch = db.batch();
      count = 0;
    }
  }

  return {
    async set(ref, data, options) {
      if (options) {
        batch.set(ref, data, options);
      } else {
        batch.set(ref, data);
      }
      count++;
      await flushIfFull();
    },
    async update(ref, data) {
      batch.update(ref, data);
      count++;
      await flushIfFull();
    },
    async flush() {
      if (count > 0) {
        await batch.commit();
        batch = db.batch();
        count = 0;
      }
    }
  };
}

async function syncSlot(db, slotConfig) {
  const { slot, clientId, clientSecret, itemIds, ownerUid } = slotConfig;
  const householdRef = db.collection('households').doc(HOUSEHOLD_ID);
  const syncStatusRef = householdRef.collection('syncStatus').doc(slot);
  const attemptAt = Timestamp.now();

  if (!clientId || !clientSecret) {
    console.log(`[${slot}] Client ID/Secret não configurados; pulando.`);
    return;
  }

  if (itemIds.length === 0) {
    await syncStatusRef.set(
      {
        lastAttemptAt: attemptAt,
        status: 'IDLE',
        activeItemsCount: 0,
        errorMessage: 'Nenhum itemId configurado. Informe PLUGGY_CPF*_ITEM_IDS.'
      },
      { merge: true }
    );
    console.log(`[${slot}] Nenhum itemId configurado; informe PLUGGY_CPF*_ITEM_IDS.`);
    return;
  }

  if (itemIds.length > 5) {
    console.warn(`[${slot}] Atenção: Meu Pluggy gratuito permite até 5 instituições (${itemIds.length} informadas).`);
  }

  await syncStatusRef.set(
    {
      lastAttemptAt: attemptAt,
      status: 'SYNCING',
      activeItemsCount: itemIds.length,
      errorMessage: null
    },
    { merge: true }
  );

  try {
    const pluggy = new PluggyClient(clientId, clientSecret);
    await pluggy.authenticate();

    const [accountsSnap, cardsSnap, invoicesSnap, billsSnap] = await Promise.all([
      householdRef.collection('accounts').get(),
      householdRef.collection('creditCards').get(),
      householdRef.collection('invoices').get(),
      householdRef.collection('scheduledBills').where('status', '==', 'PLANNED').get()
    ]);

    const existingAccounts = Object.fromEntries(accountsSnap.docs.map((d) => [d.id, d.data()]));
    const existingCards = Object.fromEntries(cardsSnap.docs.map((d) => [d.id, d.data()]));
    const existingInvoices = Object.fromEntries(invoicesSnap.docs.map((d) => [d.id, d.data()]));
    const plannedBills = billsSnap.docs.map((d) => ({
      id: d.id,
      ...d.data(),
      dueDate: d.data().dueDate?.toDate ? d.data().dueDate.toDate() : d.data().dueDate
    }));

    const fromDate = daysAgoIso(LOOKBACK_DAYS);
    let syncedAccounts = 0;
    let syncedCards = 0;
    let syncedTransactions = 0;
    let reconciledBillsCount = 0;

    for (const itemId of itemIds) {
      const item = await pluggy.getItem(itemId);
      const institutionName = item?.connector?.name || 'Banco Open Finance';
      const accounts = await pluggy.getAccounts(itemId);

      for (const acc of accounts) {
        const isCredit = String(acc.type || '').toUpperCase() === 'CREDIT';
        const batch = createBatchWriter(db);

        if (isCredit) {
          let bills = [];
          try {
            bills = await pluggy.getBills(acc.id);
          } catch (err) {
            console.warn(`[${slot}] Sem /bills para cartão ${acc.id}: ${err.message}`);
          }

          const cardDocId = `pluggy_${String(acc.id).replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 100)}`;
          const mappedCard = mapCreditCard(acc, bills, {
            slot,
            itemId,
            institutionName,
            ownerUid,
            existingCard: existingCards[cardDocId]
          });
          await batch.set(
            householdRef.collection('creditCards').doc(mappedCard.docId),
            toFirestoreTimestamps(mappedCard.data),
            { merge: true }
          );
          syncedCards++;

          for (const bill of bills) {
            const invoice = mapInvoiceFromBill(
              mappedCard.docId,
              bill,
              existingInvoices[`${mappedCard.docId}_${String(bill.dueDate || '').slice(0, 7)}`]
            );
            await batch.set(
              householdRef.collection('invoices').doc(invoice.docId),
              toFirestoreTimestamps(invoice.data),
              { merge: true }
            );
          }

          const txs = await pluggy.getTransactions(acc.id, fromDate);
          for (const tx of txs) {
            const mappedTx = mapTransaction(tx, 'CREDIT', mappedCard.docId, {});
            await batch.set(
              householdRef.collection('transactions').doc(mappedTx.docId),
              toFirestoreTimestamps(mappedTx.data),
              { merge: true }
            );
            syncedTransactions++;
          }
        } else {
          const accDocId = `pluggy_${String(acc.id).replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 100)}`;
          const mappedAcc = mapBankAccount(acc, {
            slot,
            itemId,
            institutionName,
            ownerUid,
            existingAccount: existingAccounts[accDocId],
            syncedAt: new Date()
          });
          await batch.set(
            householdRef.collection('accounts').doc(mappedAcc.docId),
            toFirestoreTimestamps(mappedAcc.data),
            { merge: true }
          );
          syncedAccounts++;

          const txs = await pluggy.getTransactions(acc.id, fromDate);
          for (const tx of txs) {
            const mappedTx = mapTransaction(tx, 'BANK', mappedAcc.docId, {});
            const matchedBill = findMatchingPlannedBill(mappedTx.data, plannedBills);

            if (matchedBill) {
              mappedTx.data.scheduledBillId = matchedBill.id;
              matchedBill.status = 'RECONCILED';
              await batch.update(householdRef.collection('scheduledBills').doc(matchedBill.id), {
                status: 'RECONCILED',
                paidAt: Timestamp.fromDate(mappedTx.data.date),
                reconciledTransactionId: mappedTx.docId,
                accountId: mappedAcc.docId
              });
              reconciledBillsCount++;
            }

            await batch.set(
              householdRef.collection('transactions').doc(mappedTx.docId),
              toFirestoreTimestamps(mappedTx.data),
              { merge: true }
            );
            syncedTransactions++;
          }
        }

        await batch.flush();
      }
    }

    await syncStatusRef.set({
      lastAttemptAt: attemptAt,
      lastSuccessAt: Timestamp.now(),
      status: 'SUCCESS',
      activeItemsCount: itemIds.length,
      errorMessage: null
    });

    console.log(
      `[${slot}] Sync OK: ${syncedAccounts} contas, ${syncedCards} cartões, ${syncedTransactions} transações, ${reconciledBillsCount} boletos conciliados.`
    );
  } catch (err) {
    await syncStatusRef.set(
      {
        lastAttemptAt: attemptAt,
        status: 'ERROR',
        activeItemsCount: itemIds.length,
        errorMessage: String(err.message || err).slice(0, 300)
      },
      { merge: true }
    );
    throw err;
  }
}

async function main() {
  const db = initFirestore();

  const slots = [
    {
      slot: 'CPF1',
      clientId: process.env.PLUGGY_CPF1_CLIENT_ID,
      clientSecret: process.env.PLUGGY_CPF1_CLIENT_SECRET,
      itemIds: parseItemIds(process.env.PLUGGY_CPF1_ITEM_IDS),
      ownerUid: process.env.PLUGGY_CPF1_OWNER_UID || 'CPF1'
    },
    {
      slot: 'CPF2',
      clientId: process.env.PLUGGY_CPF2_CLIENT_ID,
      clientSecret: process.env.PLUGGY_CPF2_CLIENT_SECRET,
      itemIds: parseItemIds(process.env.PLUGGY_CPF2_ITEM_IDS),
      ownerUid: process.env.PLUGGY_CPF2_OWNER_UID || 'CPF2'
    }
  ];

  let anyConfigured = false;
  for (const config of slots) {
    if (config.clientId && config.clientSecret) {
      anyConfigured = true;
      await syncSlot(db, config);
    }
  }

  if (!anyConfigured) {
    console.log('Nenhum slot Meu Pluggy (CPF1/CPF2) configurado ainda. Encerrando sem alterações.');
  }
}

main().catch((err) => {
  console.error('Erro fatal na sincronização Meu Pluggy:', err);
  process.exitCode = 1;
});
