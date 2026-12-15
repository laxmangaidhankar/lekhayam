/** Illustrative eligibility (spec §11.4). Dashboard only — NOT a lending decision. Integer paise. */
import type { Passport } from './passport';

export const LIMIT_CAP_PAISE = 50_000 * 100;
const ROUND_PAISE = 500 * 100;

export function suggestedLimitPaise(p: Passport): number {
  const monthlyRevenue = p.metrics.avgDailySalesPaise * Math.min(p.metrics.activeDays, 26);
  const base = Math.floor(monthlyRevenue / 4);
  const scaled = p.integrity.band === 'HIGH' ? base : p.integrity.band === 'MEDIUM' ? Math.floor((base * 6) / 10) : 0;
  const rounded = Math.floor(scaled / ROUND_PAISE) * ROUND_PAISE;
  return Math.min(LIMIT_CAP_PAISE, rounded);
}
