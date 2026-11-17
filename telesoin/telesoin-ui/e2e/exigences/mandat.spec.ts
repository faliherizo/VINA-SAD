import { test } from '@playwright/test';

import { declarerLesTests } from './verifier-exigences';

/**
 * Exigences MANDAT (DYN-01 à DYN-09) — plateforme dynamique.
 *
 * <p>Les interactions d'activation et de désactivation des modules (DYN-02) sont éprouvées en
 * détail dans `scenarios/tenants-et-roles.spec.ts` et `scenarios/catalogue-modules.spec.ts`.
 */
test.describe('Exigences MANDAT', () => {
  declarerLesTests('DYN-');
});
