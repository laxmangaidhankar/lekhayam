/** Semicircle gauge 0–100 for the trust (consistency) score. */
export function TrustGauge({ score, band }: { score: number; band: string }) {
  const r = 80, cx = 100, cy = 100;
  const angle = Math.PI * (1 - Math.max(0, Math.min(100, score)) / 100);
  const x = cx + r * Math.cos(angle), y = cy - r * Math.sin(angle);
  const color = band === 'HIGH' ? '#047857' : band === 'MEDIUM' ? '#b45309' : '#b91c1c';
  return (
    <svg viewBox="0 0 200 120" className="w-full max-w-xs" role="img" aria-label={`Trust score ${score} of 100, band ${band}`}>
      <path d={`M ${cx - r} ${cy} A ${r} ${r} 0 0 1 ${cx + r} ${cy}`} fill="none" stroke="#e7e5e4" strokeWidth="16" strokeLinecap="round" />
      {score > 0 && <path d={`M ${cx - r} ${cy} A ${r} ${r} 0 0 1 ${x} ${y}`} fill="none" stroke={color} strokeWidth="16" strokeLinecap="round" />}
      <text x={cx} y={cy - 12} textAnchor="middle" fontSize="36" fontWeight="700" fill="#1c1917">{score}</text>
      <text x={cx} y={cy + 12} textAnchor="middle" fontSize="14" fontWeight="600" fill={color}>{band}</text>
    </svg>
  );
}
