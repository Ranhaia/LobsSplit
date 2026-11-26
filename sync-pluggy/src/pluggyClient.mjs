const DEFAULT_BASE_URL = 'https://api.pluggy.ai';

export class PluggyClient {
  constructor(clientId, clientSecret, baseUrl = DEFAULT_BASE_URL) {
    this.clientId = clientId;
    this.clientSecret = clientSecret;
    this.baseUrl = baseUrl.replace(/\/$/, '');
    this.apiKey = null;
  }

  async authenticate() {
    const res = await fetch(`${this.baseUrl}/auth`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        clientId: this.clientId,
        clientSecret: this.clientSecret
      })
    });
    if (!res.ok) {
      const body = await res.text();
      throw new Error(`Pluggy /auth falhou (${res.status}): ${body}`);
    }
    const json = await res.json();
    if (!json.apiKey) {
      throw new Error('Pluggy /auth não retornou apiKey.');
    }
    this.apiKey = json.apiKey;
    return this.apiKey;
  }

  async request(path) {
    if (!this.apiKey) {
      await this.authenticate();
    }
    const res = await fetch(`${this.baseUrl}${path}`, {
      headers: {
        'X-API-KEY': this.apiKey,
        Accept: 'application/json'
      }
    });
    if (!res.ok) {
      const body = await res.text();
      throw new Error(`Pluggy GET ${path} falhou (${res.status}): ${body}`);
    }
    return res.json();
  }

  async getItems() {
    const json = await this.request('/items');
    return Array.isArray(json.results) ? json.results : [];
  }

  async getItem(itemId) {
    return this.request(`/items/${encodeURIComponent(itemId)}`);
  }

  async getAccounts(itemId) {
    const json = await this.request(`/accounts?itemId=${encodeURIComponent(itemId)}`);
    return Array.isArray(json.results) ? json.results : [];
  }

  async getBills(accountId) {
    const json = await this.request(`/bills?accountId=${encodeURIComponent(accountId)}`);
    return Array.isArray(json.results) ? json.results : [];
  }

  async getTransactions(accountId, fromIsoDate, maxPages = 10) {
    const all = [];
    let nextPath = `/v2/transactions?accountId=${encodeURIComponent(String(accountId))}`;

    for (let page = 1; page <= maxPages && nextPath; page++) {
      const json = await this.request(nextPath);
      const results = Array.isArray(json.results) ? json.results : [];
      const recent = results.filter((tx) => {
        const txDate = String(tx.date || '').slice(0, 10);
        return !fromIsoDate || !txDate || txDate >= fromIsoDate;
      });
      all.push(...recent);

      const next = json.next;
      if (!next || results.length === 0 || recent.length === 0) {
        break;
      }
      if (next.startsWith('http')) {
        const parsed = new URL(next);
        nextPath = `${parsed.pathname}${parsed.search}`;
      } else if (next.startsWith('/')) {
        nextPath = next;
      } else if (next.startsWith('?')) {
        nextPath = `/v2/transactions${next}`;
      } else {
        nextPath = `/v2/transactions?${next}`;
      }
    }
    return all;
  }
}
