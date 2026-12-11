import { HttpErrorResponse } from '@angular/common/http';
import { Component, input } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormsModule } from '@angular/forms';
import { NgTemplateOutlet } from '@angular/common';

import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { RepertoireDesPartenaires } from './repertoire-des-partenaires';
import {
  CommandeFiche,
  DetailDuPartenaire,
  Fiche,
  Partenaire,
  ServicePartenaires,
} from './service-partenaires';

/** Doublure : la disponibilité déclarée a ses propres essais; ici, seul compte qu'elle soit montée pour le bon partenaire. */
@Component({ selector: 'ts-disponibilites-du-partenaire', template: '<p class="dispo">{{ partenaire() }}</p>' })
class DisponibilitesDouble {
  readonly mode = input<string>();
  readonly partenaire = input<string>();
}

const FICHE: Fiche = {
  nom: 'Aide à domicile Nord',
  type: { identifiant: 'type-eesad', libelle: 'Entreprise d’économie sociale' },
  adresse: '1 rue Principale',
  telephone: '418-555-0100',
  courriel: 'accueil@exemple.test',
  territoires: [{ identifiant: 'T1', libelle: 'Secteur Nord' }],
  services: [{ identifiant: 'svc-1', libelle: 'Entretien ménager' }, { identifiant: 'svc-2', libelle: 'Repas' }],
  capacite: 10,
  responsables: [
    { nom: 'Responsable Un', fonction: 'Directrice', telephone: '418-555-0101', courriel: null },
    { nom: 'Responsable Deux', fonction: null, telephone: null, courriel: 'deux@exemple.test' },
  ],
  statut: 'ACTIF',
  libelleStatut: 'Actif',
  motif: null,
};

function partenaire(identifiant: string, changements: Partial<Partenaire> = {}, fiche: Partial<Fiche> = {}): Partenaire {
  return {
    identifiant, fiche: { ...FICHE, ...fiche }, recoitDesOrientations: true,
    servicesCouverts: [{ identifiant: 'svc-1', libelle: 'Entretien ménager' }], mandatsEnCours: 3,
    capaciteAtteinte: false, ...changements,
  };
}

function detail(p: Partenaire, changements: Partial<DetailDuPartenaire> = {}): DetailDuPartenaire {
  return {
    partenaire: p,
    versions: [
      { numero: 1, auteur: 'pilote', inscriteLe: '2026-01-02T10:00:00Z', fiche: p.fiche },
      { numero: 2, auteur: 'pilote', inscriteLe: '2026-02-02T10:00:00Z', fiche: { ...p.fiche, libelleStatut: 'Suspendu', motif: 'Travaux' } },
    ],
    ententes: [
      { identifiant: 'e1', reference: 'ENT-1', services: p.fiche.services, debut: '2026-01-01', fin: null, enVigueur: true, inscritePar: 'p', inscriteLe: '2026-01-01T00:00:00Z' },
      { identifiant: 'e2', reference: 'ENT-0', services: [], debut: '2025-01-01', fin: '2025-12-31', enVigueur: false, inscritePar: 'p', inscriteLe: '2025-01-01T00:00:00Z' },
    ],
    comptes: [
      { identifiant: 'c1', compte: 'partenaire.un', rattachePar: 'admin', rattacheLe: '2026-01-03T09:30:00Z', actif: true, retirePar: null, retireLe: null, motifDuRetrait: null },
      { identifiant: 'c2', compte: 'partenaire.ancien', rattachePar: 'admin', rattacheLe: '2025-01-03T09:30:00Z', actif: false, retirePar: 'admin', retireLe: '2025-06-01T08:00:00Z', motifDuRetrait: 'Départ' },
    ],
    ...changements,
  };
}

type Service = jasmine.SpyObj<ServicePartenaires>;

/** Critères 8.1 et 8.3 (ADR-0047) : le répertoire, ses fiches en versions, ses ententes et ses comptes rattachés. */
describe('Répertoire des partenaires', () => {
  let service: Service;
  let notifications: jasmine.SpyObj<Notifications>;
  let contexte: ContexteUtilisateur;

  beforeEach(() => {
    service = jasmine.createSpyObj<ServicePartenaires>('ServicePartenaires', [
      'partenaires', 'partenaire', 'inscrire', 'modifier', 'inscrireUneEntente', 'rattacher', 'retirer', 'options', 'territoires',
    ]);
    service.partenaires.and.resolveTo([partenaire('p1'), partenaire('p2', {
      recoitDesOrientations: false, capaciteAtteinte: true, servicesCouverts: [],
    }, { nom: 'Transport Sud', statut: 'SUSPENDU', libelleStatut: 'Suspendu' })]);
    service.options.and.callFake(async (type: string) => type === 'type-de-partenaire'
      ? [{ id: 'type-eesad', code: 'EESAD', libelle: 'Entreprise d’économie sociale', active: true }]
      : [{ id: 'svc-1', code: 'MEN', libelle: 'Entretien ménager', active: true }, { id: 'svc-2', code: 'REP', libelle: 'Repas', active: true }]);
    service.territoires.and.resolveTo([
      { code: 'T1', libelle: 'Secteur Nord', actif: true },
      { code: 'T9', libelle: 'Ancien secteur', actif: false },
    ]);
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['succes']);
    TestBed.configureTestingModule({
      providers: [
        { provide: ServicePartenaires, useValue: service },
        { provide: Notifications, useValue: notifications },
      ],
    });
    TestBed.overrideComponent(RepertoireDesPartenaires, {
      set: { imports: [AnnonceDuRefus, DisponibilitesDouble, FormsModule, NgTemplateOutlet] },
    });
    contexte = TestBed.inject(ContexteUtilisateur);
  });

  function connecter(roles: Role[], permissions?: string[]): void {
    contexte.definir({
      identifiant: 'u1', nomAffichage: 'Personne', etablissement: 'E1', nomEtablissement: 'Établissement', roles, permissions,
    });
  }

  async function monter(): Promise<ComponentFixture<RepertoireDesPartenaires>> {
    const fixture = TestBed.createComponent(RepertoireDesPartenaires);
    await stabiliser(fixture);
    return fixture;
  }

  async function stabiliser(fixture: ComponentFixture<RepertoireDesPartenaires>): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((fin) => setTimeout(fin));
    fixture.detectChanges();
  }

  function page(fixture: ComponentFixture<RepertoireDesPartenaires>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function bouton(fixture: ComponentFixture<RepertoireDesPartenaires>, texte: string): HTMLButtonElement {
    const trouve = [...page(fixture).querySelectorAll<HTMLButtonElement>('button')]
      .find((b) => b.textContent?.trim() === texte);
    if (!trouve) throw new Error(`Bouton introuvable : ${texte}`);
    return trouve;
  }

  function saisir(fixture: ComponentFixture<RepertoireDesPartenaires>, selecteur: string, valeur: string): void {
    const champ = page(fixture).querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
  }

  async function soumettre(fixture: ComponentFixture<RepertoireDesPartenaires>, selecteur: string): Promise<void> {
    page(fixture).querySelector<HTMLFormElement>(selecteur)!.dispatchEvent(new Event('submit'));
    await stabiliser(fixture);
  }

  async function ouvrirLaFiche(fixture: ComponentFixture<RepertoireDesPartenaires>, d: DetailDuPartenaire): Promise<void> {
    service.partenaire.and.resolveTo(d);
    page(fixture).querySelector<HTMLButtonElement>(`button[aria-label="Ouvrir la fiche de ${d.partenaire.fiche.nom}"]`)!.click();
    await stabiliser(fixture);
  }

  it('liste les partenaires : desserte, services, capacité et réception des orientations', async () => {
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = await monter();
    const lignes = [...page(fixture).querySelectorAll('li.ligne')];
    expect(lignes.length).toBe(2);
    expect(lignes[0].textContent).toContain('Territoires : Secteur Nord');
    expect(lignes[0].textContent).toContain('Services : Entretien ménager, Repas');
    expect(lignes[0].textContent).toContain('sur une capacité de 10');
    expect(lignes[0].textContent).not.toContain('capacité atteinte');
    expect(lignes[0].textContent).toContain('Reçoit des orientations pour : Entretien ménager');
    expect(lignes[1].getAttribute('data-statut')).toBe('SUSPENDU');
    expect(lignes[1].textContent).toContain('capacité atteinte');
    expect(lignes[1].textContent).toContain('Ne reçoit pas d’orientation');
    expect(page(fixture).textContent).not.toContain('Inscrire un partenaire');
  });

  it('sans capacité déclarée, rien n’en est dit; un partenaire qui reçoit sans entente le dit', async () => {
    service.partenaires.and.resolveTo([partenaire('p1', { servicesCouverts: [] }, { capacite: null })]);
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = await monter();
    expect(page(fixture).textContent).not.toContain('sur une capacité');
    expect(page(fixture).textContent).toContain('Reçoit des orientations pour : aucun service sous entente');
  });

  it('une capacité absente de la réponse (le serveur omet les nuls) ne se dit pas non plus', async () => {
    const sans = partenaire('p1');
    const fiche = Object.fromEntries(Object.entries(sans.fiche).filter(([cle]) => cle !== 'capacite')) as unknown as Fiche;
    service.partenaires.and.resolveTo([{ ...sans, fiche }]);
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = await monter();
    expect(page(fixture).textContent).toContain('Mandats en cours');
    expect(page(fixture).textContent).not.toContain('sur une capacité');
  });

  it('un répertoire vide le dit; un refus de lecture s’affiche en alerte', async () => {
    service.partenaires.and.rejectWith(new HttpErrorResponse({ status: 403, error: { detail: 'Lecture refusée.' } }));
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = await monter();
    expect(page(fixture).querySelector('[role="alert"]')?.textContent).toContain('Lecture refusée.');
    expect(page(fixture).querySelector('li.vide')?.textContent).toContain('Aucun partenaire au répertoire.');
  });

  it('ouvre la fiche : coordonnées, responsables, ententes, comptes et versions; la referme', async () => {
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = await monter();
    const d = detail(partenaire('p1'));
    await ouvrirLaFiche(fixture, d);
    expect(service.partenaire).toHaveBeenCalledWith('p1');
    const fiche = page(fixture).querySelector('[role="group"][aria-label="Fiche de Aide à domicile Nord"]')!;
    expect(fiche.textContent).toContain('418-555-0100');
    expect(fiche.querySelector('.dispo')?.textContent).toBe('p1');
    expect(fiche.textContent).toContain('Responsable Un, Directrice —');
    expect(fiche.textContent).toContain('deux@exemple.test');
    expect(fiche.textContent).toContain('ENT-1 — du 2026-01-01 au sans terme (en vigueur) : Entretien ménager, Repas');
    expect(fiche.textContent).toContain('ENT-0 — du 2025-01-01 au 2025-12-31 (hors vigueur)');
    expect(fiche.textContent).toContain('partenaire.un — rattaché par admin le 2026-01-03 09:30');
    expect(fiche.textContent).toContain('— retiré le 2025-06-01 08:00 : Départ');
    expect(fiche.textContent).toContain('Version 2 — Suspendu (Travaux), par pilote le 2026-02-02 10:00');
    expect(fiche.textContent).toContain('Version 1 — Actif, par pilote');
    // Sans droit de gestion ni de rattachement, aucun geste n'est offert.
    expect(fiche.querySelector('button')).toBeNull();

    bouton(fixture, 'Fermer la fiche').click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('[role="group"]')).toBeNull();
    expect(service.partenaire).toHaveBeenCalledTimes(1);
  });

  it('une fiche sans entente ni compte le dit; un refus de lecture de la fiche s’affiche', async () => {
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = await monter();
    await ouvrirLaFiche(fixture, detail(partenaire('p1', {}, {
      telephone: null, courriel: null, adresse: null,
      responsables: [{ nom: 'Seul', fonction: null, telephone: null, courriel: 'seul@exemple.test' }],
    }), { ententes: [], comptes: [] }));
    expect(page(fixture).textContent).toContain('Aucune entente : le partenaire ne peut recevoir d\'orientation.');
    expect(page(fixture).textContent).toContain('Aucun compte rattaché.');

    service.partenaire.and.rejectWith(new HttpErrorResponse({ status: 404 }));
    page(fixture).querySelector<HTMLButtonElement>('button[aria-label="Ouvrir la fiche de Transport Sud"]')!.click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('[role="alert"]')?.textContent).toContain('introuvable');
  });

  it('inscrit un partenaire : choix chargés une fois, territoires actifs, un premier responsable, capacité', async () => {
    connecter(['ROLE_TS_PILOTAGE']);
    const fixture = await monter();
    const inscrire = bouton(fixture, 'Inscrire un partenaire');
    expect(inscrire.getAttribute('aria-expanded')).toBe('false');
    inscrire.click();
    await stabiliser(fixture);
    expect(inscrire.getAttribute('aria-expanded')).toBe('true');
    const formulaire = page(fixture).querySelector('section[aria-labelledby="titre-inscription"] form')!;
    expect([...formulaire.querySelectorAll('#fiche-type option')].map((o) => o.textContent?.trim()))
      .toEqual(['—', 'Entreprise d’économie sociale']);
    expect(formulaire.textContent).toContain('Secteur Nord');
    expect(formulaire.textContent).not.toContain('Ancien secteur');

    saisir(fixture, '#fiche-nom', 'Nouveau partenaire');
    saisir(fixture, '#fiche-type', 'type-eesad');
    saisir(fixture, '#fiche-telephone', ' 418-555-0199 ');
    saisir(fixture, '#fiche-courriel', '   ');
    saisir(fixture, '#fiche-capacite', '4');
    saisir(fixture, '#responsable-nom-0', ' Personne Responsable ');
    saisir(fixture, '#responsable-fonction-0', '');
    saisir(fixture, '#responsable-courriel-0', 'resp@exemple.test');
    saisir(fixture, '#fiche-motif', '');
    const cases = formulaire.querySelectorAll<HTMLInputElement>('input[type="checkbox"]');
    cases[0].dispatchEvent(new Event('change'));
    cases[1].dispatchEvent(new Event('change'));
    cases[2].dispatchEvent(new Event('change'));
    cases[2].dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const inscrit = detail(partenaire('p3'));
    service.inscrire.and.resolveTo(inscrit);
    await soumettre(fixture, 'section[aria-labelledby="titre-inscription"] form');
    const commande = service.inscrire.calls.mostRecent().args[0];
    expect(commande).toEqual(jasmine.objectContaining<CommandeFiche>({
      nom: 'Nouveau partenaire', type: 'type-eesad', adresse: null, telephone: '418-555-0199', courriel: null,
      territoires: ['T1'], services: ['svc-1'], capacite: 4, statut: 'ACTIF', motif: null,
      responsables: [{ nom: 'Personne Responsable', fonction: null, telephone: null, courriel: 'resp@exemple.test' }],
    }));
    expect(notifications.succes).toHaveBeenCalledWith('Partenaire inscrit au répertoire.');
    expect(page(fixture).querySelector('[role="status"]')?.textContent).toBe('Partenaire inscrit au répertoire.');
    expect(page(fixture).querySelector('section[aria-labelledby="titre-inscription"]')).toBeNull();
    expect(service.partenaires).toHaveBeenCalledTimes(2);

    // Rouvrir ne recharge pas les choix déjà connus.
    bouton(fixture, 'Inscrire un partenaire').click();
    await stabiliser(fixture);
    expect(service.options).toHaveBeenCalledTimes(2);
  });

  it('sans accès aux référentiels ni à la structure, les codes de territoire se saisissent en clair', async () => {
    service.options.and.rejectWith(new Error('refus'));
    service.territoires.and.rejectWith(new Error('refus'));
    connecter(['ROLE_TS_ADMINISTRATION']);
    const fixture = await monter();
    bouton(fixture, 'Inscrire un partenaire').click();
    await stabiliser(fixture);
    saisir(fixture, '#fiche-nom', 'Sans choix');
    saisir(fixture, '#fiche-territoires', ' A1, ,B2 ');
    saisir(fixture, '#fiche-capacite', '');
    service.inscrire.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Le type est requis.' } }));
    await soumettre(fixture, 'section[aria-labelledby="titre-inscription"] form');
    const commande = service.inscrire.calls.mostRecent().args[0];
    expect(commande.territoires).toEqual(['A1', 'B2']);
    expect(commande.capacite).toBeNull();
    expect(commande.responsables).toEqual([]);
    expect(page(fixture).querySelector('form [role="alert"]')?.textContent).toContain('Le type est requis.');
    expect(notifications.succes).not.toHaveBeenCalled();

    bouton(fixture, 'Annuler').click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('section[aria-labelledby="titre-inscription"]')).toBeNull();
  });

  it('modifie la fiche ouverte : le formulaire repart de la fiche et de tous ses responsables', async () => {
    connecter(['ROLE_TS_PILOTAGE'], ['partenaires.repertoire.gerer']);
    const fixture = await monter();
    await ouvrirLaFiche(fixture, detail(partenaire('p1')));
    expect(page(fixture).textContent).not.toContain('Rattacher un compte');
    bouton(fixture, 'Modifier ou suspendre').click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector<HTMLInputElement>('#fiche-nom')?.value).toBe('Aide à domicile Nord');
    expect(page(fixture).querySelector<HTMLInputElement>('#responsable-nom-0')?.value).toBe('Responsable Un');
    expect(page(fixture).querySelector<HTMLInputElement>('#responsable-courriel-1')?.value).toBe('deux@exemple.test');
    saisir(fixture, '#fiche-statut', 'SUSPENDU');
    saisir(fixture, '#fiche-motif', 'Fermeture estivale');
    service.modifier.and.resolveTo(detail(partenaire('p1')));
    await soumettre(fixture, 'form[aria-label="Fiche du partenaire"]');
    const [identifiant, commande] = service.modifier.calls.mostRecent().args;
    expect(identifiant).toBe('p1');
    expect(commande.statut).toBe('SUSPENDU');
    expect(commande.motif).toBe('Fermeture estivale');
    expect(commande.territoires).toEqual(['T1']);
    expect(commande.responsables).toEqual([
      { nom: 'Responsable Un', fonction: 'Directrice', telephone: '418-555-0101', courriel: null },
      { nom: 'Responsable Deux', fonction: null, telephone: null, courriel: 'deux@exemple.test' },
    ]);
    expect(notifications.succes).toHaveBeenCalledWith('Nouvelle version de la fiche enregistrée.');
  });

  it('modifier une fiche sans responsable ni coordonnées part de champs vides', async () => {
    connecter(['ROLE_TS_PILOTAGE']);
    const fixture = await monter();
    await ouvrirLaFiche(fixture, detail(partenaire('p1', {}, {
      responsables: [], adresse: null, telephone: null, courriel: null, motif: null,
    })));
    bouton(fixture, 'Modifier ou suspendre').click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector<HTMLInputElement>('#responsable-nom-0')?.value).toBe('');
    expect(page(fixture).querySelector('#responsable-nom-1')).toBeNull();
    expect(page(fixture).querySelector<HTMLInputElement>('#fiche-telephone')?.value).toBe('');
    expect(page(fixture).textContent).not.toContain('Retirer ce responsable');
  });

  it('US-620 (8.1) : ajoute, modifie et retire plusieurs responsables à l’écran, le focus suit la rangée', async () => {
    connecter(['ROLE_TS_PILOTAGE']);
    const fixture = await monter();
    await ouvrirLaFiche(fixture, detail(partenaire('p1')));
    bouton(fixture, 'Modifier ou suspendre').click();
    await stabiliser(fixture);
    const formulaire = page(fixture).querySelector('form[aria-label="Fiche du partenaire"]')!;
    expect([...formulaire.querySelectorAll('fieldset.responsable > legend')].map((l) => l.textContent?.trim()))
      .toEqual(['Responsable 1', 'Responsable 2']);

    bouton(fixture, 'Ajouter un responsable').click();
    await stabiliser(fixture);
    expect(document.activeElement).toBe(page(fixture).querySelector('#responsable-nom-2'));
    saisir(fixture, '#responsable-nom-2', 'Responsable Trois');
    saisir(fixture, '#responsable-fonction-2', 'Coordonnatrice');
    saisir(fixture, '#responsable-telephone-2', '418-555-0103');
    saisir(fixture, '#responsable-fonction-1', 'Adjointe');

    page(fixture).querySelector<HTMLButtonElement>('button[aria-label="Retirer ce responsable (responsable 1)"]')!.click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('[role="status"]')?.textContent)
      .toBe('Responsable Responsable Un retiré du formulaire; enregistrez pour créer la nouvelle version.');
    expect(document.activeElement).toBe(page(fixture).querySelector('#responsable-nom-0'));
    expect(page(fixture).querySelector<HTMLInputElement>('#responsable-nom-0')?.value).toBe('Responsable Deux');

    service.modifier.and.resolveTo(detail(partenaire('p1')));
    await soumettre(fixture, 'form[aria-label="Fiche du partenaire"]');
    expect(service.modifier.calls.mostRecent().args[1].responsables).toEqual([
      { nom: 'Responsable Deux', fonction: 'Adjointe', telephone: null, courriel: 'deux@exemple.test' },
      { nom: 'Responsable Trois', fonction: 'Coordonnatrice', telephone: '418-555-0103', courriel: null },
    ]);
  });

  it('US-620 (8.1) : une rangée sans nom est ignorée, l’ajout s’arrête au plafond de dix et un retrait sans nom donne le rang', async () => {
    connecter(['ROLE_TS_PILOTAGE']);
    const fixture = await monter();
    bouton(fixture, 'Inscrire un partenaire').click();
    await stabiliser(fixture);
    for (let rang = 1; rang < 10; rang++) {
      bouton(fixture, 'Ajouter un responsable').click();
      await stabiliser(fixture);
    }
    expect(page(fixture).querySelectorAll('fieldset.responsable').length).toBe(10);
    expect([...page(fixture).querySelectorAll('button')].some((b) => b.textContent?.trim() === 'Ajouter un responsable')).toBeFalse();
    expect(page(fixture).textContent).toContain('au plus 10');
    // Le geste reste sans effet même appelé au-delà du plafond (raccourci clavier, double clic).
    (fixture.componentInstance as unknown as { ajouterUnResponsable(): void }).ajouterUnResponsable();
    await stabiliser(fixture);
    expect(page(fixture).querySelectorAll('fieldset.responsable').length).toBe(10);

    page(fixture).querySelector<HTMLButtonElement>('button[aria-label="Retirer ce responsable (responsable 4)"]')!.click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('[role="status"]')?.textContent)
      .toBe('Responsable 4 retiré du formulaire; enregistrez pour créer la nouvelle version.');
    expect(document.activeElement).toBe(page(fixture).querySelector('#responsable-nom-2'));
    saisir(fixture, '#responsable-nom-5', 'Seule nommée');
    saisir(fixture, '#responsable-courriel-5', 'seule@exemple.test');
    service.inscrire.and.resolveTo(detail(partenaire('p3')));
    await soumettre(fixture, 'section[aria-labelledby="titre-inscription"] form');
    expect(service.inscrire.calls.mostRecent().args[0].responsables).toEqual([
      { nom: 'Seule nommée', fonction: null, telephone: null, courriel: 'seule@exemple.test' },
    ]);
  });

  it('ajoute une entente : services cochés, dernier jour facultatif', async () => {
    connecter(['ROLE_TS_PILOTAGE']);
    const fixture = await monter();
    await ouvrirLaFiche(fixture, detail(partenaire('p1')));
    bouton(fixture, 'Ajouter une entente').click();
    await stabiliser(fixture);
    saisir(fixture, '#entente-reference', 'ENT-2');
    saisir(fixture, '#entente-debut', '2026-03-01');
    const formulaire = page(fixture).querySelector('form[aria-label="Nouvelle entente"]')!;
    formulaire.querySelectorAll<HTMLInputElement>('input[type="checkbox"]')[1].dispatchEvent(new Event('change'));
    service.inscrireUneEntente.and.resolveTo(detail(partenaire('p1')));
    await soumettre(fixture, 'form[aria-label="Nouvelle entente"]');
    expect(service.inscrireUneEntente).toHaveBeenCalledWith('p1', {
      reference: 'ENT-2', services: ['svc-2'], debut: '2026-03-01', fin: null,
    });
    expect(notifications.succes).toHaveBeenCalledWith('Entente inscrite.');

    bouton(fixture, 'Ajouter une entente').click();
    await stabiliser(fixture);
    saisir(fixture, '#entente-reference', 'ENT-3');
    saisir(fixture, '#entente-debut', '2026-04-01');
    saisir(fixture, '#entente-fin', '2026-12-31');
    await soumettre(fixture, 'form[aria-label="Nouvelle entente"]');
    expect(service.inscrireUneEntente.calls.mostRecent().args[1]).toEqual({
      reference: 'ENT-3', services: [], debut: '2026-04-01', fin: '2026-12-31',
    });
  });

  it('rattache puis retire un compte du portail, avec motif', async () => {
    connecter(['ROLE_TS_ADMINISTRATION']);
    const fixture = await monter();
    await ouvrirLaFiche(fixture, detail(partenaire('p1')));
    bouton(fixture, 'Rattacher un compte').click();
    await stabiliser(fixture);
    saisir(fixture, '#compte-identifiant', '  partenaire.deux ');
    service.rattacher.and.resolveTo(detail(partenaire('p1')));
    await soumettre(fixture, 'form[aria-label="Rattacher un compte"]');
    expect(service.rattacher).toHaveBeenCalledWith('p1', 'partenaire.deux');
    expect(notifications.succes).toHaveBeenCalledWith('Compte rattaché au partenaire.');

    page(fixture).querySelector<HTMLButtonElement>('button[aria-label="Retirer le compte partenaire.un"]')!.click();
    await stabiliser(fixture);
    expect(page(fixture).querySelectorAll('form[aria-label="Retirer le compte partenaire.un"]').length).toBe(1);
    saisir(fixture, '#retrait-motif', 'Fin de contrat');
    service.retirer.and.rejectWith(new HttpErrorResponse({ status: 500 }));
    await soumettre(fixture, 'form[aria-label="Retirer le compte partenaire.un"]');
    expect(page(fixture).querySelector('form [role="alert"]')?.textContent).toContain('Le serveur a refusé la demande.');

    service.retirer.and.resolveTo(detail(partenaire('p1')));
    await soumettre(fixture, 'form[aria-label="Retirer le compte partenaire.un"]');
    expect(service.retirer).toHaveBeenCalledWith('p1', 'c1', 'Fin de contrat');
    expect(notifications.succes).toHaveBeenCalledWith('Rattachement retiré.');
    expect(page(fixture).querySelector('form[aria-label="Retirer le compte partenaire.un"]')).toBeNull();
  });

  it('un refus au rechargement qui suit un geste réussi s’affiche comme refus de lecture', async () => {
    connecter(['ROLE_TS_ADMINISTRATION']);
    const fixture = await monter();
    await ouvrirLaFiche(fixture, detail(partenaire('p1')));
    bouton(fixture, 'Rattacher un compte').click();
    await stabiliser(fixture);
    saisir(fixture, '#compte-identifiant', 'x');
    service.rattacher.and.resolveTo(detail(partenaire('p1')));
    service.partenaires.and.rejectWith(new HttpErrorResponse({ status: 403, error: { detail: 'Plus de droit de lecture.' } }));
    await soumettre(fixture, 'form[aria-label="Rattacher un compte"]');
    expect(page(fixture).querySelector('p.erreur[role="alert"]')?.textContent).toContain('Plus de droit de lecture.');
  });
});
