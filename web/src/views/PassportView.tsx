import { Badge } from '../components/Badge';
import { TrustGauge } from '../components/TrustGauge';
import { suggestedLimitPaise } from '../lib/eligibility';
import { ALL_FLAG_CODES, FLAG_INFO } from '../lib/flags';
import { bpToPct, formatPaise } from '../lib/passport';
import type { VerifyResult } from '../lib/verify';
import { AttestationBadge } from '../components/AttestationBadge';

function Metric({ label, value, sub }: { label: string; value: string; sub?: string }) {
  return (
    <div className="rounded-2xl border border-stone-200 bg-white p-4">
      <div className="text-sm text-stone-500">{label}</div>
      <div className="mt-1 text-2xl font-bold">{value}</div>
      {sub && <div className="mt-1 text-sm text-stone-500">{sub}</div>}
    </div>
  );
}

export default function PassportView({ result, onBack }: { result: VerifyResult; onBack: () => void }) {
  const p = result.passport;
  return (
    <div className="space-y-6">
      <button onClick={onBack} className="text-sm text-stone-600 hover:underline">← Scan another</button>

      <section className="rounded-2xl border border-stone-200 bg-white p-6">
        <h2 className="text-lg font-semibold">Verification</h2>
        <ul className="mt-3 space-y-1">
          {result.checks.map((c) => (
            <li key={c.id} className="flex items-start gap-2">
              <span aria-hidden>{c.ok ? '✅' : '❌'}</span>
              <span className={c.ok ? '' : 'font-semibold text-red-800'}>{c.label}</span>
              {c.detail && <span className="text-sm text-stone-500">— {c.detail}</span>}
            </li>
          ))}
        </ul>
      </section>

      {!p ? null : (
        <>
          <section className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-stone-200 bg-white p-6">
            <div>
              <h1 className="text-2xl font-bold">{p.vendor.alias}</h1>
              <p className="text-stone-600">{p.vendor.category.replace(/_/g, ' ').toLowerCase()} · {p.vendor.city}</p>
              <p className="text-sm text-stone-500">Period {p.period.fromDay} → {p.period.toDay}</p>
            </div>
            <div className="flex flex-wrap gap-2">
              {result.ok ? <Badge tone="ok">Signature valid ✅</Badge> : <Badge tone="bad">Not verified ❌</Badge>}
              <AttestationBadge keyFp={result.keyFp} passport={p} />
            </div>
          </section>

          {!result.ok && (
            <p className="rounded-xl bg-red-50 p-4 font-semibold text-red-800">
              This passport did not pass verification. Do not rely on the figures below.
            </p>
          )}

          <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Metric label="Average daily sales" value={formatPaise(p.metrics.avgDailySalesPaise)} sub={`Total ${formatPaise(p.metrics.totalSalesPaise)}`} />
            <Metric label="Active days" value={String(p.metrics.activeDays)} sub={`${p.metrics.salesCount} sales recorded`} />
            <Metric label="Cash / UPI" value={`${bpToPct(p.metrics.cashShareBp)} / ${bpToPct(p.metrics.upiShareBp)}`} />
            <Metric label="Udhaar repayment" value={bpToPct(p.metrics.udhaarRepaymentBp)} sub={`Outstanding ${formatPaise(p.metrics.udhaarOutstandingPaise)}`} />
          </section>

          <section className="grid gap-4 md:grid-cols-3">
            <div className="rounded-2xl border border-stone-200 bg-white p-6">
              <h3 className="font-semibold">Daily sales distribution</h3>
              <p className="mt-1 text-xs text-stone-500">The passport holds aggregates only, so there is no day-by-day chart.</p>
              <dl className="mt-3 space-y-1">
                <div className="flex justify-between"><dt>Median day</dt><dd className="font-semibold">{formatPaise(p.metrics.medianDailySalesPaise)}</dd></div>
                <div className="flex justify-between"><dt>Weak day (10th pct.)</dt><dd className="font-semibold">{formatPaise(p.metrics.p10DailySalesPaise)}</dd></div>
                <div className="flex justify-between"><dt>Stock purchases</dt><dd className="font-semibold">{formatPaise(p.metrics.stockPurchasesPaise)}</dd></div>
                <div className="flex justify-between"><dt>Manual entries</dt><dd className="font-semibold">{bpToPct(p.integrity.manualShareBp)}</dd></div>
              </dl>
            </div>
            <div className="flex flex-col items-center rounded-2xl border border-stone-200 bg-white p-6">
              <h3 className="self-start font-semibold">Trust (consistency) score</h3>
              <TrustGauge score={p.integrity.trustScore} band={p.integrity.band} />
              <p className="text-sm text-stone-600">
                Ledger chain {p.integrity.chainValid ? 'valid' : 'BROKEN'} · {p.integrity.chainLength} entries
              </p>
            </div>
            <div className="rounded-2xl border border-stone-200 bg-white p-6">
              <h3 className="font-semibold">Consistency checks</h3>
              <ul className="mt-3 space-y-2">
                {ALL_FLAG_CODES.map((code) => {
                  const n = p.integrity.flags[code] ?? 0;
                  return (
                    <li key={code} className="text-sm" title={FLAG_INFO[code].explain}>
                      <span aria-hidden>{n > 0 ? '⚠️' : '✓'}</span>{' '}
                      <span className={n > 0 ? 'font-semibold text-amber-900' : 'text-stone-600'}>{FLAG_INFO[code].title}</span>
                      {n > 0 && <span className="text-stone-500"> ×{n}</span>}
                      {n > 0 && <div className="ml-5 text-xs text-stone-500">{FLAG_INFO[code].explain}</div>}
                    </li>
                  );
                })}
              </ul>
            </div>
          </section>

          <section className="rounded-2xl border-2 border-dashed border-stone-300 bg-white p-6">
            <h3 className="font-semibold">Illustrative eligibility</h3>
            <p className="text-sm text-stone-500">Illustrative, not a lending decision.</p>
            <p className="mt-2 text-3xl font-bold">{result.ok ? formatPaise(suggestedLimitPaise(p)) : '—'}</p>
            <p className="mt-1 text-xs text-stone-500">25% of monthly revenue (avg daily × min(active days, 26)) × band factor (HIGH 1.0, MEDIUM 0.6, LOW 0), rounded down to ₹500, capped at ₹50,000.</p>
          </section>
        </>
      )}

      <footer className="border-t border-stone-200 pt-4 text-sm text-stone-500">
        Raw customer data and recordings are never shared. Data is tamper-evident, scored for consistency.
      </footer>
    </div>
  );
}
