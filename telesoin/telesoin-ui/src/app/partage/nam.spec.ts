import { FormControl } from '@angular/forms';

import {
  formaterNam,
  namEstFeminin,
  namEstValide,
  normaliserNam,
  validateurNam,
} from './nam';

/**
 * Numéro d'assurance maladie — l'algorithme de contrôle, éprouvé côté interface.
 *
 * <p>Le fichier affirmait en commentaire être « vérifié par les mêmes cas que la version Java du
 * serveur ». Il ne l'était par aucun essai : la phrase décrivait une intention. Les numéros repris
 * ici sont ceux des essais du domaine — {@code LAVJ50010111} et {@code BOUM48610709} — de sorte que
 * les deux implantations se contredisent bruyamment si l'une dérive.
 *
 * <p>L'enjeu n'est pas cosmétique. Un contrôle trop strict refuse une personne réellement assurée
 * au moment de l'inscrire ; trop laxiste, il laisse entrer un numéro erroné qui rattachera des
 * mesures au mauvais dossier. Les deux fautes se découvrent tard, et la seconde ne se découvre
 * parfois jamais.
 */
describe('Numéro d’assurance maladie', () => {
  const MASCULIN = 'LAVJ50010111';
  const FEMININ = 'BOUM48610709';

  describe('normalisation', () => {
    it('accepte la saisie telle qu’une personne l’écrit, séparateurs et minuscules compris', () => {
      expect(normaliserNam('lavj-5001-0111')).toBe(MASCULIN);
      expect(normaliserNam(' LAVJ 5001 0111 ')).toBe(MASCULIN);
    });

    it('traite l’absence de valeur comme une chaîne vide, sans lever', () => {
      // Le champ est optionnel dans plusieurs formulaires : lever ici casserait l'écran avant que
      // « required » n'ait eu l'occasion de dire ce qui manque.
      expect(normaliserNam(null)).toBe('');
      expect(normaliserNam(undefined)).toBe('');
    });
  });

  describe('présentation', () => {
    it('groupe par quatre, y compris pendant la frappe', () => {
      expect(formaterNam('LAVJ')).toBe('LAVJ');
      expect(formaterNam('LAVJ5001')).toBe('LAVJ-5001');
      expect(formaterNam(MASCULIN)).toBe('LAVJ-5001-0111');
    });
  });

  describe('validité', () => {
    it('reconnaît les numéros que le serveur tient pour valides', () => {
      expect(namEstValide(MASCULIN)).toBeTrue();
      expect(namEstValide(FEMININ)).toBeTrue();
      // La même valeur écrite comme une personne la saisit doit valoir la même chose.
      expect(namEstValide('lavj-5001-0111')).toBeTrue();
    });

    it('refuse un chiffre de contrôle faux', () => {
      // Une seule position change. C'est exactement l'erreur que le chiffre de contrôle existe
      // pour attraper : une transcription à un caractère près.
      expect(namEstValide('LAVJ50010112')).toBeFalse();
    });

    it('refuse une structure qui n’est pas « quatre lettres, huit chiffres »', () => {
      expect(namEstValide('LAV150010111')).toBeFalse();
      expect(namEstValide('LAVJ5001011A')).toBeFalse();
      expect(namEstValide('LAVJ500101')).toBeFalse();
      expect(namEstValide('LAVJ500101110')).toBeFalse();
      expect(namEstValide('')).toBeFalse();
    });

    it('refuse un mois ou un jour impossibles', () => {
      // Le mois est encodé, majoré de cinquante au féminin : « 13 » et « 63 » sont donc tous deux
      // hors bornes, et il serait facile de ne contrôler que le premier.
      expect(namEstValide('LAVJ50130111')).toBeFalse();
      expect(namEstValide('LAVJ50630111')).toBeFalse();
      expect(namEstValide('LAVJ50010011')).toBeFalse();
      expect(namEstValide('LAVJ50013211')).toBeFalse();
    });
  });

  describe('sexe encodé dans le mois', () => {
    it('lit le féminin au mois majoré de cinquante', () => {
      expect(namEstFeminin(FEMININ)).toBeTrue();
      expect(namEstFeminin(MASCULIN)).toBeFalse();
    });

    it('le lit aussi sur une saisie non normalisée', () => {
      expect(namEstFeminin('boum-4861-0709')).toBeTrue();
    });
  });

  describe('validateur de formulaire', () => {
    it('laisse un champ vide à « required » plutôt que de le déclarer invalide', () => {
      // Deux messages d'erreur pour un seul champ vide — « obligatoire » et « format invalide » —
      // font douter la personne de ce qu'elle a saisi, alors qu'elle n'a rien saisi du tout.
      expect(validateurNam()(new FormControl(''))).toBeNull();
      expect(validateurNam()(new FormControl(null))).toBeNull();
    });

    it('signale un numéro invalide sous une clef que le gabarit peut lire', () => {
      expect(validateurNam()(new FormControl('LAVJ50010112'))).toEqual({ nam: true });
      expect(validateurNam()(new FormControl(MASCULIN))).toBeNull();
    });
  });
});
