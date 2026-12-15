/** Plain-language explanations of plausibility flags (spec §10). */
export const FLAG_INFO: Record<string, { title: string; explain: string }> = {
  CHAIN_BROKEN: { title: 'Ledger chain broken', explain: 'A recorded entry was changed after capture. The passport cannot be trusted.' },
  REPLAYED_NOTE: { title: 'Banknote shown again', explain: 'The same banknote serial was counted as incoming more than once within 24 hours.' },
  DUPLICATE_SCENE: { title: 'Repeated counter scene', explain: 'Several sales on the same day look visually identical, which suggests staged sales.' },
  BURST: { title: 'Burst of sales', explain: 'More sales in one minute than this vendor normally records.' },
  CLOCK_ROLLBACK: { title: 'Clock moved back', explain: "The phone's clock was set backwards while recording." },
  MANUAL_HEAVY: { title: 'Many manual entries', explain: 'A large share of sales value was typed in by hand rather than captured automatically.' },
  STOCK_MISMATCH: { title: 'Sales vs stock mismatch', explain: 'Sales are much higher than stock purchases would support.' },
  PRE_LOAN_SPIKE: { title: 'Recent spike', explain: 'Sales in the last 7 days are far above the previous 3 weeks.' },
  CASH_SHARE_SHIFT: { title: 'Cash share shifted', explain: 'The cash/UPI mix changed sharply compared with history.' },
  OFF_HOURS: { title: 'Off-hours sales', explain: 'Many sales were recorded outside the usual operating hours.' },
  LOW_HISTORY: { title: 'Short history', explain: 'Fewer than 14 active days. Band is capped at MEDIUM.' },
};

export const ALL_FLAG_CODES = Object.keys(FLAG_INFO);
