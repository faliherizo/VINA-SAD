import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { RepresentationDeLUsager } from './representation-de-l-usager';
import { ServiceFicheUsager } from './service-fiche-usager';
import { InvitationRemise } from './service-portail-de-l-usager';
import {
  InaptitudeConsignee,
  Representant,
  ServiceRepresentationDeLUsager,
  VueRepresentation,
} from './service-representation-de-l-usager';

const QUALITES = [
  { id: 'q-tuteur', code: 'TUTEUR', libelle: 'Tuteur ou tutrice', active: true, parent: null,
    attributs: { exigeUnePieceJustificative: 'true', lieeALaMinorite: 'false' } },
  { id: 'q-proche', code: 'PROCHE_AIDANT', libelle: 'Proche aidant désigné', active: true, parent: null,
    attributs: { exigeUnePieceJustificative: 'false', lieeALaMinorite: 'false' } },
  { id: 'q-retiree', code: 'ANCIENNE', libelle: 'Ancienne qualité', active: false, parent: null },
];

function representant(valeurs: Partial<Representant> = {}): Representant {
  return {
    identifiant: 'r-1', nom: 'Marc Boucher', qualite: 'q-tuteur', compte: 'marc.boucher',
    piece: { nature: 'Jugement de tutelle', reference: '500-14-000123' }, echeanceDeRevue: '2027-12-12',
    etat: 'EN_VIGUEUR',
    gestes: { designePar: 'inf.julie', designeLe: '2026-12-12T15:00:00Z', revuePar: null, revueLe: null, finPar: null,
      finLe: null },
    motifDeFin: null, ...valeurs,
  };
}

function inaptitude(valeurs: Partial<InaptitudeConsignee> = {}): InaptitudeConsignee {
  return {
    identifiant: 'i-1', constateeLe: '2026-12-01', precision: 'Tutelle au majeur', consigneePar: 'inf.julie',
    consigneeLe: '2026-12-02T15:00:00Z', leveePar: null, leveeLe: null, ...valeurs,
  };
}

const VIDE: VueRepresentation = {
  age: 78, seuil: 14, sousLeSeuil: false, inaptitude: null, inaptitudesLevees: [], representants: [],
  echeanceProposee: '2027-12-12',
  regles: { delaiDeRevueEnMois: 12, preavisDeRevueEnJours: 30, accesDuParentApresLeSeuil: true, retraitALEcheance: true },
};

const REMISE: InvitationRemise = {
  invitation: { identifiant: 'inv-1', nature: 'PROCHE', etat: 'ACTIVE', emiseA: '2026-12-12T15:00:00Z',
    echeance: '2026-12-15T15:00:00Z', emisePar: 'inf.julie', revoqueeA: null, nomDuProche: 'Paul Roy' },
  codeDeRemise: 'K7MQ3PXW', lienDActivation: '/activation#jeton=abc', remise: { lien: 'EN_PERSONNE', code: 'EN_PERSONNE' },
};

const attendre = (ms: number): Promise<void> => new Promise((fin) => setTimeout(fin, ms));

/** US-646 (ADR-0263) : l'inaptitude consignée et levée, le représentant désigné, invité, revu et terminé. */
describe('Représentation et inaptitude de l’usager', () => {
  let service: jasmine.SpyObj<ServiceRepresentationDeLUsager>;
  let fiches: jasmine.SpyObj<ServiceFicheUsager>;
  let fixture: ComponentFixture<RepresentationDeLUsager>;

  beforeEach(() => {
    service = jasmine.createSpyObj<ServiceRepresentationDeLUsager>('ServiceRepresentationDeLUsager',
      ['lire', 'qualites', 'consignerLInaptitude', 'leverLInaptitude', 'designer', 'inviter', 'reviser', 'mettreFin']);
    service.qualites.and.resolveTo(QUALITES);
    fiches = jasmine.createSpyObj<ServiceFicheUsager>('ServiceFicheUsager', ['chercherDesProches']);
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ServiceRepresentationDeLUsager, useValue: service },
        { provide: ServiceFicheUsager, useValue: fiches }],
    });
  });

  async function monter(vue: VueRepresentation): Promise<void> {
    service.lire.and.resolveTo(vue);
    fixture = TestBed.createComponent(RepresentationDeLUsager);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.detectChanges();
    await stable();
  }

  async function stable(): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => racine().textContent ?? '';
  const annonce = (): string => racine().querySelector('[role="status"].annonce')?.textContent?.trim() ?? '';
  const alerte = (): string => racine().querySelector('[role="alert"]')?.textContent?.trim() ?? '';

  function bouton(libelle: string): HTMLButtonElement | undefined {
    return [...racine().querySelectorAll('button')].find((un) => un.textContent?.trim() === libelle);
  }

  async function cliquer(libelle: string): Promise<void> {
    const trouve = bouton(libelle);
    expect(trouve).withContext(libelle).toBeDefined();
    trouve!.click();
    await stable();
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLTextAreaElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function choisir(selecteur: string, valeur: string): void {
    const liste = racine().querySelector<HTMLSelectElement>(selecteur)!;
    liste.value = valeur;
    liste.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  async function soumettre(): Promise<void> {
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stable();
  }

  it('sans inaptitude ni représentant : le dit, avec l’âge, le seuil et les règles de l’établissement', async () => {
    await monter(VIDE);

    expect(texte()).toContain('78 ans');
    expect(texte()).toContain('14 ans (paramètre de l’établissement)');
    expect(texte()).toContain("Aucune inaptitude n'est consignée à la fiche.");
    expect(texte()).toContain("Aucun représentant n'est désigné.");
    expect(texte()).toContain("la représentation prend fin. Au seuil d'âge, l'accès du parent est maintenu");
    expect(bouton('Consigner une inaptitude')).toBeDefined();
    expect(bouton('Désigner un proche déjà inscrit')).toBeDefined();
  });

  it('sous le seuil : l’avertit; sans retrait ni accès du parent, les règles le disent', async () => {
    await monter({ ...VIDE, age: 10, sousLeSeuil: true,
      regles: { ...VIDE.regles, accesDuParentApresLeSeuil: false, retraitALEcheance: false } });

    expect(texte()).toContain("L'usager n'a pas encore 14 ans : il n'a pas son propre compte.");
    expect(texte()).toContain('demeure, et l’équipe est avisée');
    expect(texte()).toMatch(/l'accès du parent prend fin/);
  });

  it('une lecture refusée se dit, sans rien montrer d’autre; un référentiel illisible nomme la qualité « retirée »',
    async () => {
      service.qualites.and.rejectWith(new Error('500'));
      service.lire.and.rejectWith(new Error('403'));
      fixture = TestBed.createComponent(RepresentationDeLUsager);
      fixture.componentRef.setInput('usager', 'u-1');
      fixture.detectChanges();
      await stable();
      expect(texte()).toContain('La représentation ne peut pas être lue pour le moment.');

      service.lire.and.resolveTo({ ...VIDE, representants: [representant()] });
      fixture.componentRef.setInput('usager', 'u-2');
      fixture.detectChanges();
      await stable();
      expect(texte()).toContain('Qualité retirée du référentiel');
    });

  it('consigne l’inaptitude : exige le jour et la précision, puis annonce la suspension', async () => {
    await monter(VIDE);
    await cliquer('Consigner une inaptitude');
    await soumettre();
    expect(alerte()).toBe('Inscrivez le jour du constat et sa précision.');

    saisir('#inaptitude-constatee-le', '2026-12-01');
    saisir('#inaptitude-precision', ' Tutelle au majeur ');
    service.consignerLInaptitude.and.resolveTo({ inaptitude: 'i-1' });
    service.lire.and.resolveTo({ ...VIDE, inaptitude: inaptitude() });
    await soumettre();

    expect(service.consignerLInaptitude).toHaveBeenCalledOnceWith('u-1', '2026-12-01', ' Tutelle au majeur ');
    expect(annonce()).toBe("Inaptitude consignée : le compte de l'usager est suspendu.");
    expect(texte()).toContain('Tutelle au majeur');
    expect(texte()).toContain('Consignée par inf.julie');
    expect(bouton("Lever l'inaptitude")).toBeDefined();
  });

  it('annuler la consignation referme le formulaire; un refus le garde ouvert', async () => {
    await monter(VIDE);
    await cliquer('Consigner une inaptitude');
    saisir('#inaptitude-constatee-le', '2026-12-01');
    saisir('#inaptitude-precision', 'Évaluation');
    service.consignerLInaptitude.and.rejectWith(new Error('422'));
    await soumettre();
    expect(racine().querySelector('form')).not.toBeNull();

    await cliquer('Annuler');
    expect(racine().querySelector('form')).toBeNull();
  });

  it('lève l’inaptitude après confirmation; montre l’historique des inaptitudes levées', async () => {
    await monter({ ...VIDE, inaptitude: inaptitude(),
      inaptitudesLevees: [inaptitude({ identifiant: 'i-0', precision: 'Première évaluation', leveePar: 'inf.marc',
        leveeLe: '2026-11-20T15:00:00Z' })] });
    expect(texte()).toContain('Inaptitudes levées');
    expect(texte()).toContain('levée par inf.marc');

    await cliquer("Lever l'inaptitude");
    expect(texte()).toContain("Lever l'inaptitude ? L'usager peut de nouveau être invité au portail");
    await cliquer('Annuler');
    expect(bouton('Oui, lever')).toBeUndefined();

    await cliquer("Lever l'inaptitude");
    service.leverLInaptitude.and.resolveTo();
    service.lire.and.resolveTo(VIDE);
    await cliquer('Oui, lever');
    expect(service.leverLInaptitude).toHaveBeenCalledOnceWith('u-1');
    expect(annonce()).toBe('Inaptitude levée.');
  });

  it('désigne un proche choisi parmi les comptes, avec sa qualité et sa pièce', async () => {
    await monter(VIDE);
    fiches.chercherDesProches.and.resolveTo([{ valeur: 'Marc Boucher', libelle: 'Marc Boucher', details: 'marc.boucher' }]);
    await cliquer('Désigner un proche déjà inscrit');
    expect([...racine().querySelectorAll('#representation-qualite option')].map((option) => option.textContent?.trim()))
      .toEqual(['—', 'Tuteur ou tutrice', 'Proche aidant désigné']);

    await soumettre();
    expect(alerte()).toBe('Choisissez un représentant parmi les suggestions.');

    saisir('#representation-representant', 'mar');
    await attendre(320);
    await stable();
    racine().querySelector<HTMLElement>('[role="option"]')!.click();
    await stable();
    await soumettre();
    expect(alerte()).toBe('Choisissez la qualité du représentant.');

    choisir('#representation-qualite', 'q-tuteur');
    expect(racine().querySelector('#representation-nature')?.getAttribute('aria-required')).toBe('true');
    saisir('#representation-nature', 'Jugement de tutelle');
    await soumettre();
    expect(alerte()).toBe('Inscrivez la nature et la référence de la pièce, ou aucune des deux.');

    saisir('#representation-reference', '500-14-000123');
    saisir('#representation-echeance', '2027-06-30');
    service.designer.and.resolveTo({ representation: 'r-1', consentement: 'c-1' });
    service.lire.and.resolveTo({ ...VIDE, representants: [representant()] });
    await soumettre();

    expect(service.designer).toHaveBeenCalledOnceWith('u-1', 'marc.boucher', { qualite: 'q-tuteur',
      natureDeLaPiece: 'Jugement de tutelle', referenceDeLaPiece: '500-14-000123', echeanceDeRevue: '2027-06-30' });
    expect(annonce()).toBe('Marc Boucher représente l’usager.');
    expect(texte()).toContain('Tuteur ou tutrice');
    expect(texte()).toContain('Compte marc.boucher');
    expect(texte()).toContain('Pièce : Jugement de tutelle, 500-14-000123');
  });

  it('invite un nouveau représentant sans pièce; le code s’affiche une fois, puis se retire', async () => {
    await monter(VIDE);
    await cliquer('Inviter un nouveau représentant');
    await soumettre();
    expect(alerte()).toBe('Inscrivez le nom du représentant.');

    saisir('#representation-nom', ' Paul Roy ');
    choisir('#representation-qualite', 'q-proche');
    expect(racine().querySelector('#representation-nature')?.getAttribute('aria-required')).toBe('false');
    service.inviter.and.resolveTo({ representation: 'r-2', invitation: REMISE });
    service.lire.and.resolveTo({ ...VIDE, representants: [representant({ identifiant: 'r-2', nom: 'Paul Roy',
      qualite: 'q-proche', compte: null, piece: null, etat: 'EN_ATTENTE_DE_L_ACTIVATION' })] });
    await soumettre();

    expect(service.inviter).toHaveBeenCalledOnceWith('u-1', ' Paul Roy ', { qualite: 'q-proche',
      natureDeLaPiece: null, referenceDeLaPiece: null, echeanceDeRevue: null },
    { canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE', langue: 'fr-CA' });
    expect(texte()).toContain('K7MQ 3PXW');
    expect(texte()).toContain("En attente de l'activation");
    expect(texte()).toContain('Compte à ouvrir par l’invitation');
    expect(texte()).toContain('Sans pièce justificative');
  });

  it('revoit un représentant : le formulaire reprend sa qualité et sa pièce', async () => {
    await monter({ ...VIDE, representants: [representant({ etat: 'A_REVISER' })] });
    expect(texte()).toContain('À revoir bientôt');
    await cliquer('Revoir Marc Boucher');
    expect(texte()).toContain('Revoir la représentation de Marc Boucher');
    expect(racine().querySelector<HTMLInputElement>('#representation-reference')!.value).toBe('500-14-000123');

    service.reviser.and.resolveTo();
    service.lire.and.resolveTo({ ...VIDE, representants: [representant({
      gestes: { ...representant().gestes, revuePar: 'inf.marc', revueLe: '2026-12-13T15:00:00Z' } })] });
    await soumettre();

    expect(service.reviser).toHaveBeenCalledOnceWith('u-1', 'r-1', { qualite: 'q-tuteur',
      natureDeLaPiece: 'Jugement de tutelle', referenceDeLaPiece: '500-14-000123', echeanceDeRevue: null });
    expect(annonce()).toBe('Revue enregistrée.');
    expect(texte()).toContain('Revu par inf.marc');
  });

  it('met fin à une représentation après confirmation; terminée, elle dit son motif et n’offre plus de geste',
    async () => {
      await monter({ ...VIDE, representants: [representant({ etat: 'REVUE_ECHUE' })] });
      expect(texte()).toContain('Revue échue');
      await cliquer('Mettre fin à la représentation de Marc Boucher');
      expect(texte()).toContain("Son consentement est révoqué : il perd aussitôt l'accès au dossier.");

      service.mettreFin.and.resolveTo();
      service.lire.and.resolveTo({ ...VIDE, representants: [representant({ etat: 'TERMINEE',
        motifDeFin: 'SEUIL_D_AGE_ATTEINT',
        gestes: { ...representant().gestes, finPar: 'systeme', finLe: '2026-12-20T05:00:00Z' } })] });
      await cliquer('Oui, mettre fin');

      expect(service.mettreFin).toHaveBeenCalledOnceWith('u-1', 'r-1');
      expect(annonce()).toBe('La représentation de Marc Boucher a pris fin.');
      expect(texte()).toContain('Terminée');
      expect(texte()).toContain("seuil d'âge atteint");
      expect(bouton('Revoir Marc Boucher')).toBeUndefined();
    });

  it('chaque motif de fin et chaque état ont leur libellé', async () => {
    await monter({ ...VIDE, representants: [
      representant({ identifiant: 'a', etat: 'TERMINEE', motifDeFin: 'RETRAIT_PAR_L_EQUIPE',
        gestes: { ...representant().gestes, finPar: 'inf.julie', finLe: '2026-12-20T05:00:00Z' } }),
      representant({ identifiant: 'b', etat: 'TERMINEE', motifDeFin: 'ECHEANCE_DE_REVUE_DEPASSEE',
        gestes: { ...representant().gestes, finPar: 'systeme', finLe: '2026-12-20T05:00:00Z' } }),
      representant({ identifiant: 'c', etat: 'EN_VIGUEUR' }),
    ] });

    expect(texte()).toContain("retrait par l'équipe");
    expect(texte()).toContain('échéance de revue dépassée');
    expect(texte()).toContain('En vigueur');
  });
});
