import { expect, test } from 'vitest';
import { BRAND_NAME } from './brand';

test('brand name is set', () => {
  expect(BRAND_NAME.length).toBeGreaterThan(0);
});
