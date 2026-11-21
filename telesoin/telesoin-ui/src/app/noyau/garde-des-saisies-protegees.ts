import { inject } from '@angular/core';
import { CanDeactivateFn } from '@angular/router';

import { SaisiesProtegees } from './saisies-protegees';

/**
 * Garde de route (critère 4.5 du Devis, ADR-0057) : on ne quitte pas un écran sans avoir décidé du sort
 * d'une saisie non enregistrée.
 */
export const gardeDesSaisiesProtegees: CanDeactivateFn<unknown> = () => inject(SaisiesProtegees).confirmerLaSortie();
