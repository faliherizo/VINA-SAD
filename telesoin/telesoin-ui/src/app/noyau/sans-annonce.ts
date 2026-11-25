import { HttpContextToken } from '@angular/common/http';

/**
 * Requête dont l'échec ne s'annonce pas : l'appelant a de quoi s'en passer.
 *
 * <p>C'est le cas des libellés de l'interface (critère 1.2, ADR-0087) : s'ils ne peuvent pas être lus,
 * l'interface garde ses libellés livrés. Annoncer cet échec ouvrirait un message d'erreur à chaque
 * chargement, pour une panne que personne n'a à corriger.
 */
export const SANS_ANNONCE = new HttpContextToken<boolean>(() => false);
