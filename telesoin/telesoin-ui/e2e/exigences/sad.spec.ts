import { test } from '@playwright/test';

import { declarerLesTests } from './verifier-exigences';

/** Exigences PROPOSITION SAD (FONC-P01 à P14) — à confirmer par le Devis. */
test.describe('Exigences PROPOSITION SAD', () => {
  declarerLesTests('FONC-P');
});
