import { chiffrementWebCrypto, TROUSSEAU_INDISPONIBLE } from '../chiffrement';
import { CoffreDeTournee } from '../coffre';
import { PaquetDeTournee, VisiteDeTournee } from '../contrats';
import { StockageBrut, Trousseau } from '../ports';

/** Doublure du trousseau du système : une table en mémoire, déclarée sécurisée. */
export class TrousseauEnMemoire implements Trousseau {
  readonly estSecurise = true;
  readonly cles = new Map<string, string>();

  async lire(cle: string) {
    return this.cles.get(cle) ?? null;
  }

  async ecrire(cle: string, valeur: string) {
    this.cles.set(cle, valeur);
  }

  async effacer(cle: string) {
    this.cles.delete(cle);
  }
}

/** Doublure d'AsyncStorage : ce qu'elle contient est ce qu'un voleur de l'appareil lirait. */
export class StockageEnMemoire implements StockageBrut {
  readonly valeurs = new Map<string, string>();

  async getItem(cle: string) {
    return this.valeurs.get(cle) ?? null;
  }

  async setItem(cle: string, valeur: string) {
    this.valeurs.set(cle, valeur);
  }

  async removeItem(cle: string) {
    this.valeurs.delete(cle);
  }

  /** Tout le contenu brut, concaténé : pour y chercher du texte en clair. */
  toutLeTexte(): string {
    return [...this.valeurs.values()].join('\n');
  }
}

export class HorlogeReglable {
  constructor(public maintenant: Date) {}

  readonly horloge = () => this.maintenant;

  avancer(millisecondes: number) {
    this.maintenant = new Date(this.maintenant.getTime() + millisecondes);
  }
}

export function coffreChiffre(horloge: HorlogeReglable) {
  const trousseau = new TrousseauEnMemoire();
  const stockage = new StockageEnMemoire();
  const coffre = new CoffreDeTournee({
    trousseau,
    chiffrement: chiffrementWebCrypto(),
    stockage,
    horloge: horloge.horloge,
  });
  return { coffre, trousseau, stockage };
}

/** Coffre en mémoire seulement : pour les essais de volume, où le chiffrement n'est pas en cause. */
export function coffreEnMemoire(horloge: HorlogeReglable) {
  return new CoffreDeTournee({
    trousseau: TROUSSEAU_INDISPONIBLE,
    chiffrement: null,
    stockage: new StockageEnMemoire(),
    horloge: horloge.horloge,
  });
}

export function identifiantsSuivis(): () => string {
  let rang = 0;
  return () => `00000000-0000-4000-8000-${String(++rang).padStart(12, '0')}`;
}

export const VISITE: VisiteDeTournee = {
  occurrence: 'occ-1',
  jour: '2026-11-20',
  debut: '09:00',
  fin: '10:00',
  mode: 'Domicile',
  service: 'Soins infirmiers',
  lieu: 'Domicile',
  usager: 'usager-1',
  annulee: false,
  versionDuService: 0,
};

export const PAQUET: PaquetDeTournee = {
  intervenant: 'inf.tremblay',
  du: '2026-11-20',
  au: '2026-11-20',
  telechargeA: '2026-11-20T12:00:00Z',
  expireA: '2026-11-21T12:00:00Z',
  visites: [
    { ...VISITE, occurrence: 'occ-2', debut: '13:00', fin: '13:30', usager: 'usager-2' },
    VISITE,
    { ...VISITE, occurrence: 'occ-3', jour: '2026-11-21', usager: null, annulee: true },
  ],
  dossiers: [
    {
      usager: 'usager-1',
      nom: 'Gagnon, Rita',
      adresse: '12 rue des Pins, Gaspé',
      consignes: ['Animal : chien agressif'],
      plans: ['Plan SAD — Marcher dix minutes (aide technique)'],
    },
  ],
};
