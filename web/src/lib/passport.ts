/** Passport payload (spec §11.1). Mirrors android/core/.../passport/Passport.kt. */
export interface Passport {
  v: number;
  pid: string;
  issuedAtMs: number;
  expiresAtMs: number;
  period: { fromDay: string; toDay: string };
  vendor: { alias: string; category: string; city: string };
  metrics: {
    activeDays: number;
    totalSalesPaise: number;
    avgDailySalesPaise: number;
    medianDailySalesPaise: number;
    p10DailySalesPaise: number;
    salesCount: number;
    cashShareBp: number;
    upiShareBp: number;
    stockPurchasesPaise: number;
    udhaarOutstandingPaise: number;
    udhaarRepaymentBp: number;
  };
  integrity: {
    chainValid: boolean;
    chainLength: number;
    chainHeadHash: string;
    manualShareBp: number;
    flags: Record<string, number>;
    trustScore: number;
    band: 'HIGH' | 'MEDIUM' | 'LOW';
  };
  device: { keyFp: string; securityLevel: string; appVersion: string };
  challenge?: string;
}

export function formatPaise(paise: number): string {
  const neg = paise < 0;
  const abs = Math.abs(paise);
  const rupees = Math.floor(abs / 100);
  const p = abs % 100;
  const s = rupees.toLocaleString('en-IN') + (p ? '.' + String(p).padStart(2, '0') : '');
  return (neg ? '-' : '') + '₹' + s;
}

export const bpToPct = (bp: number) => `${(bp / 100).toFixed(bp % 100 === 0 ? 0 : 1)}%`;
