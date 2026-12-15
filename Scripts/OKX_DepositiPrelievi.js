// Scarica lo storico dei depositi e dei prelievi on-chain di OKX (asset/deposit-history e
// asset/withdrawal-history), solo per leggerne l'hash della transazione: i movimenti stessi
// arrivano dai bills (OKX_Bills.js), che NON portano l'hash (il loro billId non e' un hash).
//
// Niente viene importato da qui: il chiamante Java (Principale_DatiTrasferimento) abbina ogni
// record a un deposito/prelievo gia' in archivio e ne scrive l'hash nella nota.
//
// argv: exchangeId apiKey secret startDate(ms) tokens passphrase hostname
// (stessa posizione degli altri script OKX: passphrase e hostname in CODA, tokens non usato).
// Output su stdout: { "okx_depositi": [...], "okx_prelievi": [...], "okx_hostname": "...", "error": "..." }

const ccxt = require('ccxt');

const LIMIT = 100;          // massimo consentito da OKX per pagina
const MAX_PAGINE = 100;     // 10.000 record per tipo: ben oltre un conto reale
const PAUSA_PAGINA_MS = 1200;
const HOSTNAME_CANDIDATI = ['my.okx.com', 'eea.okx.com', 'www.okx.com', 'app.okx.com'];
// Gli unici due errori che dicono "la chiave non e' su QUESTO dominio" (vedi OKX_Bills.js)
const CHIAVE_ALTROVE = ['50119', '50111'];

function log(msg) { console.error(`[Node-LOG] ${msg}`); }
function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }

function codiceErroreOKX(e) {
  const trovato = String((e && e.message) || '').match(/"code"\s*:\s*"?(\d+)"?/);
  return trovato ? trovato[1] : null;
}

async function risolviHostname(exchange, preferito) {
  const candidati = preferito
    ? [preferito, ...HOSTNAME_CANDIDATI.filter(h => h !== preferito)]
    : [...HOSTNAME_CANDIDATI];
  let ultimo = 'nessun dominio OKX ha risposto correttamente';
  for (const host of candidati) {
    exchange.hostname = host;
    try {
      await exchange.privateGetAssetDepositHistory({ limit: '1' });
      return { hostname: host };
    } catch (e) {
      const codice = codiceErroreOKX(e);
      ultimo = codice ? `errore OKX ${codice}` : String(e.message || e).slice(0, 120);
      if (codice && !CHIAVE_ALTROVE.includes(codice)) return { errore: ultimo, hostname: host };
      await sleep(300);
    }
  }
  return { errore: ultimo };
}

/** Pagina andando a ritroso con `after` (timestamp ms): i record piu' vecchi di startTime si scartano. */
async function scarica(exchange, metodo, startTime) {
  const out = [];
  const visti = new Set();
  let after;
  for (let pagina = 0; pagina < MAX_PAGINE; pagina++) {
    const params = { limit: String(LIMIT) };
    if (after) params.after = after;
    const r = await exchange[metodo](params);
    const dati = (r && r.data) || [];
    let tsMin = Number.MAX_SAFE_INTEGER;
    for (const x of dati) {
      const ts = Number(x.ts);
      if (ts < tsMin) tsMin = ts;
      const id = x.depId || x.wdId || `${x.txId}|${x.ts}`;
      if (visti.has(id)) continue;
      visti.add(id);
      if (ts >= startTime) out.push(x);
    }
    if (dati.length < LIMIT || tsMin < startTime) break;
    after = String(tsMin);
    await sleep(PAUSA_PAGINA_MS);
  }
  return out;
}

async function main() {
  const [, , exchangeId, apiKey, secret, startDateArg = "0", , passphrase = "", hostnameArg = ""] = process.argv;
  const startTime = Number(startDateArg) > 0 ? Number(startDateArg) : 0;

  const ExchangeClass = ccxt[exchangeId] || ccxt.okx;
  const exchange = new ExchangeClass({ apiKey, secret, password: passphrase, enableRateLimit: true, timeout: 60000 });
  try {
    await exchange.loadTimeDifference();
    exchange.options.adjustForTimeDifference = true;
  } catch (e) { /* non bloccante */ }

  const risoluzione = await risolviHostname(exchange, hostnameArg.trim());
  if (risoluzione.errore) {
    console.log(JSON.stringify({ okx_depositi: [], okx_prelievi: [], okx_hostname: risoluzione.hostname || "", error: risoluzione.errore }));
    return;
  }
  exchange.hostname = risoluzione.hostname;

  try {
    const depositi = await scarica(exchange, 'privateGetAssetDepositHistory', startTime);
    await sleep(PAUSA_PAGINA_MS);
    const prelievi = await scarica(exchange, 'privateGetAssetWithdrawalHistory', startTime);
    log(`Depositi ${depositi.length}, prelievi ${prelievi.length}`);
    console.log(JSON.stringify({ okx_depositi: depositi, okx_prelievi: prelievi, okx_hostname: risoluzione.hostname }));
  } catch (e) {
    const codice = codiceErroreOKX(e);
    console.log(JSON.stringify({ okx_depositi: [], okx_prelievi: [], okx_hostname: risoluzione.hostname,
      error: codice ? `errore OKX ${codice}` : String(e.message || e).slice(0, 200) }));
  }
}

main().catch(e => {
  console.error(`[Node-LOG] errore: ${String(e.message || e).slice(0, 200)}`);
  process.exit(1);
});
