import { Badge } from './Badge';
import type { Passport } from '../lib/passport';

/** Device attestation badge. Online attestation check arrives in phase 13. */
export function AttestationBadge(_: { keyFp?: string; passport: Passport }) {
  return <Badge tone="neutral">Device attestation: not checked</Badge>;
}
