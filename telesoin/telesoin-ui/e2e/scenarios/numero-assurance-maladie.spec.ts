import { expect, test } from '@playwright/test';

import { estRecevable, fabriquerUnNumero, numeroInedit } from '../librairie/numero-assurance-maladie';

/**
 * La fabrique de numéros d'assurance maladie des scénarios.
 *
 * <p>Elle réimplante l'algorithme du domaine — importer la classe Angular depuis un scénario
 * entraînerait tout le cadre applicatif dans le processus d'essai. Deux implantations d'une même
 * règle divergent tôt ou tard ; ces essais bornent le risque, et le serveur, qui refuse un numéro
 * invalide, le borne une seconde fois.
 */

test.describe('Numéro d’assurance maladie fabriqué', () => {
  test('tient pour recevables les numéros du jeu de démonstration', () => {
    /*
     * Ces numéros sont ceux que la base de démonstration porte, et que le serveur accepte.
     *
     * L'un d'eux passe par la branche du dix-neuvième siècle : deux chiffres seulement codent
     * l'année, et le domaine accepte le chiffre de contrôle des deux lectures. Une fabrique qui
     * ignorerait cette particularité déclarerait invalide un numéro que le serveur reçoit — et
     * c'est exactement l'écart que cet essai est là pour attraper.
     */
    for (const numero of ['TREL48031212', 'GAGR52110518', 'BOUS73062012', 'ROYN90101013']) {
      expect(estRecevable(numero), `${numero} doit être recevable`).toBe(true);
    }
  });

  test('fabrique des numéros que le domaine accepterait', () => {
    for (let essai = 0; essai < 30; essai += 1) {
      const numero = numeroInedit();
      expect(estRecevable(numero), `${numero} doit être recevable`).toBe(true);
    }
  });

  test('reproduit un numéro dont l’année est celle du vingtième siècle', () => {
    expect(
      fabriquerUnNumero({ racine: 'TREL', annee: 1948, mois: 3, jour: 12, feminin: true }),
    ).toBe('TREL48531216');
  });

  test('produit une forme structurellement valide', () => {
    for (let essai = 0; essai < 20; essai += 1) {
      expect(numeroInedit()).toMatch(/^[A-Z]{4}\d{8}$/);
    }
  });

  test('encode le sexe dans le mois, comme le domaine le lit', () => {
    const feminin = fabriquerUnNumero({
      racine: 'ESSA', annee: 1960, mois: 7, jour: 15, feminin: true,
    });
    const masculin = fabriquerUnNumero({
      racine: 'ESSA', annee: 1960, mois: 7, jour: 15, feminin: false,
    });

    expect(Number.parseInt(feminin.slice(6, 8), 10)).toBe(57);
    expect(Number.parseInt(masculin.slice(6, 8), 10)).toBe(7);
    // Le chiffre de contrôle diffère : il porte le sexe autant que le mois.
    expect(feminin.slice(-1)).not.toBe(masculin.slice(-1));
  });
});
