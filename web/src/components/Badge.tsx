export function Badge({ tone, children }: { tone: 'ok' | 'bad' | 'warn' | 'neutral'; children: React.ReactNode }) {
  const cls = {
    ok: 'bg-emerald-100 text-emerald-900 ring-emerald-300',
    bad: 'bg-red-100 text-red-900 ring-red-300',
    warn: 'bg-amber-100 text-amber-900 ring-amber-300',
    neutral: 'bg-stone-100 text-stone-800 ring-stone-300',
  }[tone];
  return <span className={`inline-flex items-center gap-1 rounded-full px-3 py-1 text-sm font-semibold ring-1 ${cls}`}>{children}</span>;
}
