import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Regles, ReglesDesTypesDePartenaires, TypeRegle, Version, VueReglesDesTypes, saisieDe } from './regles-des-types-de-partenaires';
import { commeLApi } from '../../noyau/reponses-de-l-api.spec';

/** Règles par type de prestataire (critère 8.3, ADR-0141) : lire, saisir, publier une version, relire l'historique. */
describe('Écran des règles par type de prestataire', () => {
  let fixture: ComponentFixture<ReglesDesTypesDePartenaires>;
  let http: HttpTestingController;
  const racine = urlApi('/api/administration/regles-des-types-de-partenaires');
  const EESAD = '00000000-0000-0000-0000-0000000000e1';
  const RI = '00000000-0000-0000-0000-0000000000a1';
  const ORDONNANCE = { identifiant: '00000000-0000-0000-0000-0000000000c1', libelle: 'Ordonnance' };
  const PHOTO = { identifiant: '00000000-0000-0000-0000-0000000000c2', libelle: 'Photo' };
  const fermees: Regles = commeLApi<Regles>({
    fonctions: [],
    renseignements: [],
    piecesVisibles: [],
    piecesDeposables: [],
    dureeMaximaleDuMandat: null,
    secondFacteur: 'APPLICATION_D_AUTHENTIFICATION',
    plages: [],
    comptesMaximum: 0,
    approbationDesServicesDeclares: true,
  });
  const ouvertes: Regles = commeLApi<Regles>({
    fonctions: ['ORIENTATIONS', 'MESSAGES'],
    renseignements: ['NOM_DE_L_USAGER'],
    piecesVisibles: [ORDONNANCE],
    piecesDeposables: [],
    dureeMaximaleDuMandat: 90,
    secondFacteur: 'APPLICATION_D_AUTHENTIFICATION',
    plages: [{ jours: ['MONDAY', 'FRIDAY'], debut: '08:00', fin: '17:00' }],
    comptesMaximum: null,
    approbationDesServicesDeclares: true,
  });
  const version: Version = { numero: 2, par: 'admin', le: '2026-11-26T15:00:00Z', motif: 'Entente 2027', regles: ouvertes };
  const eesad: TypeRegle = { type: { identifiant: EESAD, libelle: 'EÉSAD' }, actif: true, regle: true, version, regles: ouvertes };
  const ri: TypeRegle = { type: { identifiant: RI, libelle: 'RI' }, actif: false, regle: false, version: null, regles: fermees };
  const vue = (types: TypeRegle[], categories = [ORDONNANCE, PHOTO]): VueReglesDesTypes => ({
    types,
    fonctions: ['ORIENTATIONS', 'MESSAGES', 'SIGNALEMENTS', 'CONFIRMATION_DES_SERVICES', 'SERVICES_DECLARES',
      'DISPONIBILITES', 'PIECES_PARTAGEES', 'DEPOT_DE_PIECES'],
    renseignements: ['NOM_DE_L_USAGER', 'OBJET_DE_LA_DEMANDE', 'MOTIF_DE_L_ORIENTATION', 'ECHEANCE'],
    categoriesDePieces: categories,
  });

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => page().textContent ?? '';
  const bouton = (debut: string): HTMLButtonElement =>
    Array.from(page().querySelectorAll<HTMLButtonElement>('button')).find((un) => un.textContent!.trim().startsWith(debut))!;
  const caseDe = (libelle: string, rang = 0): HTMLInputElement =>
    Array.from(page().querySelectorAll<HTMLLabelElement>('label.case')).filter((un) => un.textContent!.trim() === libelle)[rang]!
      .querySelector('input')!;
  const cocher = (libelle: string, coche: boolean, rang = 0): void => {
    const caseACocher = caseDe(libelle, rang);
    caseACocher.checked = coche;
    caseACocher.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  };
  const saisir = (selecteur: string, valeur: string, evenement = 'input'): void => {
    const champ = page().querySelector<HTMLInputElement | HTMLTextAreaElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
  };

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  async function demarrer(reponse: VueReglesDesTypes): Promise<void> {
    fixture = TestBed.createComponent(ReglesDesTypesDePartenaires);
    fixture.detectChanges();
    expect(texte()).toContain('Chargement…');
    http.expectOne(racine).flush(reponse);
    await stabiliser();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ReglesDesTypesDePartenaires],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('montre le premier type, sa version en vigueur et ses règles cochées', async () => {
    await demarrer(vue([eesad, ri]));

    const options = Array.from(page().querySelectorAll('option')).map((option) => option.textContent!.trim());
    expect(options).toEqual(['EÉSAD — version 2', 'RI (inactif) — non réglé, fermé']);
    expect(texte()).toContain('Règles de EÉSAD');
    expect(texte()).toContain('Version 2 en vigueur, publiée par admin');
    expect(texte()).toContain('Entente 2027');
    expect(caseDe('Recevoir des orientations, les accepter, les refuser et les commenter').checked).toBeTrue();
    expect(caseDe('Signaler un écart ou un événement').checked).toBeFalse();
    expect(caseDe('Nom de l’usager').checked).toBeTrue();
    expect(caseDe('Ordonnance', 0).checked).toBeTrue();
    expect(caseDe('Ordonnance', 1).checked).toBeFalse();
    expect(page().querySelector<HTMLInputElement>('#regle-duree')!.value).toBe('90');
    expect(page().querySelector<HTMLInputElement>('#regle-comptes')!.disabled).toBeTrue();
    expect(caseDe('Lundi').checked).toBeTrue();
    expect(caseDe('Mardi').checked).toBeFalse();
    expect(page().querySelector<HTMLInputElement>('#plage-debut-0')!.value).toBe('08:00');
    expect(texte()).toContain('Publier la version 3');
  });

  it('un type non réglé se dit fermé; aucune fonction, aucune plage, aucune catégorie le disent aussi', async () => {
    await demarrer(vue([ri], []));

    expect(texte()).toContain('Ce type n’a jamais été réglé');
    expect(texte()).toContain('les partenaires de ce type n’ont pas de portail');
    expect(texte()).toContain('le portail n’est ouvert à aucune heure');
    expect(texte()).toContain('Aucune catégorie de pièces active');
    expect(texte()).toContain('Publier la version 1');
  });

  it('saisit chaque règle puis publie la version suivante, et en annonce le numéro', async () => {
    await demarrer(vue([eesad, ri]));
    const notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');

    cocher('Signaler un écart ou un événement', true);
    cocher('Écrire à l’établissement sur un mandat', false);
    cocher('Échéance de la demande', true);
    cocher('Photo', true, 1);
    cocher('Ordonnance', false, 0);
    saisir('#regle-duree', '30');
    cocher('Aucun nombre maximal', false);
    saisir('#regle-comptes', '4');
    cocher('Les services déclarés attendent la reconnaissance de l’équipe', false);
    cocher('Mardi', true);
    cocher('Lundi', false);
    saisir('#plage-fin-0', '18:30', 'change');
    bouton('Ajouter une plage').click();
    fixture.detectChanges();
    saisir('#plage-debut-1', '09:00', 'change');
    bouton('Retirer la plage 2').click();
    fixture.detectChanges();
    saisir('#regle-motif', '  Entente 2028  ');
    fixture.detectChanges();
    bouton('Publier la version 3').click();

    const requete = http.expectOne(`${racine}/${EESAD}/versions`);
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({
      fonctions: ['ORIENTATIONS', 'SIGNALEMENTS'],
      renseignements: ['NOM_DE_L_USAGER', 'ECHEANCE'],
      piecesVisibles: [],
      piecesDeposables: [PHOTO.identifiant],
      dureeMaximaleDuMandat: 30,
      secondFacteur: 'APPLICATION_D_AUTHENTIFICATION',
      plages: [{ jours: ['TUESDAY', 'FRIDAY'], debut: '08:00', fin: '18:30' }],
      comptesMaximum: 4,
      approbationDesServicesDeclares: false,
      motif: 'Entente 2028',
    });
    requete.flush(vue([{ ...eesad, version: { ...version, numero: 3 } }, ri]));
    await stabiliser();

    expect(notifications.succes).toHaveBeenCalledWith('Règles publiées', 'Version 3 des règles de EÉSAD.');
    expect(texte()).toContain('Publier la version 4');
  });

  it('les limites se cochent « sans limite » et se rétablissent à leur plus petite valeur', async () => {
    await demarrer(vue([eesad]));

    cocher('Aucune durée maximale', true);
    fixture.detectChanges();
    expect(page().querySelector<HTMLInputElement>('#regle-duree')!.disabled).toBeTrue();
    cocher('Aucune durée maximale', false);
    cocher('Aucun nombre maximal', false);
    fixture.detectChanges();
    expect(page().querySelector<HTMLInputElement>('#regle-duree')!.value).toBe('1');
    expect(page().querySelector<HTMLInputElement>('#regle-comptes')!.value).toBe('0');
    saisir('#regle-duree', '');
    fixture.detectChanges();
    expect(page().querySelector<HTMLInputElement>('#regle-duree')!.value).toBe('0');
  });

  it('change de type, puis montre son historique sur demande', async () => {
    await demarrer(vue([eesad, ri]));

    const choix = page().querySelector<HTMLSelectElement>('#type-choisi')!;
    choix.value = RI;
    choix.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(texte()).toContain('Règles de RI');

    bouton('Voir les versions publiées de RI').click();
    http.expectOne(`${racine}/${RI}/versions`).flush([]);
    await stabiliser();
    expect(texte()).toContain('Aucune version publiée.');

    choix.value = EESAD;
    choix.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    bouton('Voir les versions publiées de EÉSAD').click();
    http.expectOne(`${racine}/${EESAD}/versions`).flush([version, { ...version, numero: 1, motif: 'Création', regles: fermees }]);
    await stabiliser();
    expect(texte()).toContain('Version 2 — admin');
    expect(texte()).toContain('Ouvre : Recevoir des orientations, les accepter, les refuser et les commenter, Écrire à l’établissement sur un mandat');
    expect(texte()).toContain('Ouvre : aucune fonction');
  });

  it('un refus du serveur laisse la saisie; un historique illisible garde le bouton', async () => {
    await demarrer(vue([eesad]));

    bouton('Publier la version 3').click();
    http.expectOne(`${racine}/${EESAD}/versions`).flush({ message: 'Ces règles sont déjà celles du type' }, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(texte()).toContain('Règles de EÉSAD');

    bouton('Voir les versions publiées de EÉSAD').click();
    http.expectOne(`${racine}/${EESAD}/versions`).flush('panne', { status: 500, statusText: 'Erreur' });
    await stabiliser();
    expect(bouton('Voir les versions publiées de EÉSAD')).toBeTruthy();
  });

  it('dit que les règles n’ont pas pu être lues', async () => {
    fixture = TestBed.createComponent(ReglesDesTypesDePartenaires);
    fixture.detectChanges();
    http.expectOne(racine).flush('panne', { status: 500, statusText: 'Erreur' });
    await stabiliser();

    expect(texte()).toContain('Les règles par type n’ont pas pu être lues.');
  });

  it('sans aucun type, rien n’est à régler', async () => {
    await demarrer(vue([]));

    expect(page().querySelector('#titre-regles')).toBeNull();
    expect(page().querySelectorAll('option').length).toBe(0);
  });

  it('US-624 : le second facteur est obligatoire, nommé, et aucune case ne permet de l’écarter', async () => {
    await demarrer(vue([eesad]));

    const groupe = page().querySelector('.second-facteur') as HTMLElement;
    expect(groupe.getAttribute('role')).toBe('group');
    expect(groupe.textContent).toContain('Application d’authentification (code à six chiffres)');
    expect(groupe.textContent).toContain('il ne s’écarte pas');
    expect(groupe.querySelector('input')).toBeNull();
    expect(texte()).not.toContain('Exiger un second facteur');
  });

  it('un facteur que l’écran ne connaît pas encore se lit sous son code', async () => {
    await demarrer(vue([{ ...eesad, regles: { ...ouvertes, secondFacteur: 'CLE_MATERIELLE' } }]));

    expect((page().querySelector('.second-facteur__valeur') as HTMLElement).textContent?.trim()).toBe('CLE_MATERIELLE');
  });

  it('reprend des règles en vigueur en saisie, motif vide', () => {
    expect(saisieDe(ouvertes)).toEqual({
      fonctions: ['ORIENTATIONS', 'MESSAGES'],
      renseignements: ['NOM_DE_L_USAGER'],
      piecesVisibles: [ORDONNANCE.identifiant],
      piecesDeposables: [],
      duree: 90,
      comptes: null,
      secondFacteur: 'APPLICATION_D_AUTHENTIFICATION',
      approbationDesServicesDeclares: true,
      plages: ouvertes.plages,
      motif: '',
    });
  });
});
