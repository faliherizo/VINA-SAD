import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../../noyau/modules-offerts';
import { Notifications } from '../../noyau/notifications';
import { GestionDuSuivi } from './gestion-du-suivi';

const ALERTES = urlApi('/api/tableau-bord/usagers/u-1/alertes');
const PARC = urlApi('/api/parc/usagers/u-1');

const APPAREILS = [
  { numeroDeSerie: 'SN-001', libelleFamille: 'Tensiomètre', modele: 'TX-200', libelleEtat: 'Chez l’usager',
    attribueA: '2026-03-15T12:00:00Z', reattributions: 2 },
  { numeroDeSerie: 'SN-002', libelleFamille: 'Saturomètre', modele: 'OX-9', libelleEtat: 'Chez l’usager',
    reattributions: 0 },
];
const ALERTE = { identifiant: 'al-1', niveau: 'Élevé', motif: 'Tension systolique haute', etat: 'Ouverte',
  genereeA: '2026-11-30T14:05:00Z' };

/** Appareils, alertes et conduite du suivi d'un usager : suspendre, réactiver, clore avec motif. */
describe('Gestion du suivi', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<GestionDuSuivi>;
  let permissions: Set<string>;
  let voitLeParc: boolean;
  let parcOffert: ReturnType<typeof signal<boolean | null>>;
  let succes: jasmine.Spy;
  let invite: jasmine.Spy;
  let modifications: number;

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const textes = (selecteur: string): string[] =>
    [...page().querySelectorAll(selecteur)].map((element) => element.textContent!.replace(/\s+/g, ' ').trim());
  const bouton = (texte: string): HTMLButtonElement =>
    [...page().querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent?.trim() === texte)!;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  function monter(etatSuivi = 'Suivi actif'): void {
    fixture = TestBed.createComponent(GestionDuSuivi);
    fixture.componentRef.setInput('identifiant', 'u-1');
    fixture.componentRef.setInput('etatSuivi', etatSuivi);
    modifications = 0;
    fixture.componentInstance.suiviModifie.subscribe(() => modifications++);
    fixture.detectChanges();
  }

  async function lire(appareils: unknown[] | null, alertes: unknown[]): Promise<void> {
    if (appareils !== null) {
      http.expectOne(PARC).flush(appareils);
    }
    const lecture = http.expectOne((requete) => requete.url === ALERTES);
    expect(lecture.request.params.get('limite')).toBe('50');
    lecture.flush(alertes);
    await stabiliser();
  }

  beforeEach(() => {
    permissions = new Set(['prise-en-charge.suivis.gerer']);
    voitLeParc = true;
    parcOffert = signal<boolean | null>(true);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        { provide: ContexteUtilisateur, useValue: {
          possedeLaPermission: (permission: string) => permissions.has(permission),
          possedeUnDes: () => voitLeParc,
        } },
        { provide: ModulesOfferts, useValue: { charger: () => Promise.resolve(), aMontrer: () => parcOffert() } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    succes = spyOn(TestBed.inject(Notifications), 'succes');
    invite = spyOn(window, 'prompt');
  });

  afterEach(() => http.verify());

  it('montre les appareils posés chez la personne et toutes ses alertes', async () => {
    monter();
    await lire(APPAREILS, [ALERTE]);
    expect(textes('.ts-etiquette')).toEqual(['Suivi en cours']);
    expect(textes('h3')).toEqual(['Appareils chez la personne', 'Toutes les alertes du dossier']);
    expect(textes('.liste')[0]).toContain('Tensiomètre — TX-200');
    const metas = textes('.meta');
    expect(metas[0]).toContain('N° SN-001 · Chez l’usager');
    expect(metas[0]).toContain('· posé le');
    expect(metas[0]).toContain('2026');
    expect(metas[0]).toContain('· 2 réattribution(s)');
    expect(metas[1]).toBe('N° SN-002 · Chez l’usager');
    expect(textes('.liste')[1]).toContain('Tension systolique haute');
    expect(metas[2]).toContain('Élevé · Ouverte ·');
  });

  it('sans appareil ni alerte, chaque colonne le dit', async () => {
    monter();
    await lire([], []);
    expect(textes('p.vide')).toEqual(['Aucun appareil attribué.', 'Aucune alerte produite pour cette personne.']);
  });

  it('sans le droit de voir le parc, l’explique sans le demander au serveur', async () => {
    voitLeParc = false;
    monter();
    await lire(null, []);
    expect(textes('p.vide')[0]).toBe('Le détail des appareils posés chez la personne relève de l\'équipe de soins et du magasin.');
  });

  it('module du parc éteint : sa colonne disparaît; offre en attente : rien n’est lu avant de la connaître', async () => {
    parcOffert.set(null);
    monter();
    await stabiliser();
    http.expectNone((requete) => requete.url === ALERTES);
    parcOffert.set(false);
    await stabiliser();
    await lire(null, [ALERTE]);
    expect(textes('h3')).toEqual(['Toutes les alertes du dossier']);
  });

  it('une lecture en échec laisse les deux listes vides', async () => {
    monter();
    http.expectOne(PARC).flush({}, { status: 500, statusText: 'Panne' });
    http.expectOne((requete) => requete.url === ALERTES).flush([ALERTE]);
    await stabiliser();
    expect(textes('p.vide')).toEqual(['Aucun appareil attribué.', 'Aucune alerte produite pour cette personne.']);
  });

  it('sans le droit de conduire le suivi, aucun geste n’est offert', async () => {
    permissions.clear();
    monter();
    await lire(APPAREILS, []);
    expect(bouton('Suspendre le suivi')).toBeUndefined();
    expect(bouton('Clore le suivi')).toBeUndefined();
  });

  it('suspend avec le motif demandé, l’annonce et le signale au dossier; sans motif, ne fait rien', async () => {
    monter();
    await lire([], []);
    invite.and.returnValue(null);
    bouton('Suspendre le suivi').click();
    await stabiliser();
    http.expectNone(urlApi('/api/suivis/u-1/suspension'));

    invite.and.returnValue('Hospitalisation');
    bouton('Suspendre le suivi').click();
    const suspension = http.expectOne(urlApi('/api/suivis/u-1/suspension'));
    expect(suspension.request.body).toEqual({ motif: 'Hospitalisation' });
    suspension.flush({});
    await stabiliser();
    expect(invite).toHaveBeenCalledWith('Pourquoi le suivi est-il suspendu ? (hospitalisation, absence prolongée…)');
    expect(succes).toHaveBeenCalledWith('Suivi suspendu.');
    expect(page().querySelector('[role="status"]')?.textContent).toBe('Suivi suspendu.');
    expect(modifications).toBe(1);
  });

  it('un suivi suspendu se réactive; un refus du serveur n’annonce rien', async () => {
    monter('Suivi suspendu temporairement');
    await lire([], []);
    expect(textes('.ts-etiquette')).toEqual(['Reprise en attente']);
    expect(bouton('Suspendre le suivi')).toBeUndefined();

    bouton('Réactiver le suivi').click();
    http.expectOne(urlApi('/api/suivis/u-1/reactivation')).flush({}, { status: 409, statusText: 'Conflit' });
    await stabiliser();
    expect(succes).not.toHaveBeenCalled();
    expect(modifications).toBe(0);

    bouton('Réactiver le suivi').click();
    const reactivation = http.expectOne(urlApi('/api/suivis/u-1/reactivation'));
    expect(reactivation.request.body).toEqual({});
    reactivation.flush({});
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Suivi réactivé.');
    expect(modifications).toBe(1);
  });

  it('clore propose les motifs de la liste, puis une note facultative; sans motif, ne fait rien', async () => {
    monter();
    await lire([], []);
    invite.and.returnValue('');
    bouton('Clore le suivi').click();
    await stabiliser();
    http.expectNone(urlApi('/api/suivis/u-1/cloture'));
    const [question, defaut] = invite.calls.mostRecent().args as [string, string];
    expect(defaut).toBe('TERMINE_COMME_PREVU');
    expect(question.split('\n')).toEqual([
      'Motif de clôture :', 'TERMINE_COMME_PREVU — Suivi terminé comme prévu',
      'RETRAIT_VOLONTAIRE — Retrait volontaire de l\'usager', 'RETRAIT_MOTIF_CLINIQUE — Retrait pour un motif clinique',
      'HOSPITALISATION — Hospitalisation', 'CHANGEMENT_MILIEU_VIE — Changement de milieu de vie',
      'PROBLEME_ADHESION — Problème d\'adhésion', 'PROBLEME_TECHNOLOGIQUE — Problème technologique',
      'PROBLEME_CONNECTIVITE — Problème de connectivité', 'PERTE_OU_BRIS_EQUIPEMENT — Perte ou bris de l\'équipement',
      'DECES — Décès',
    ]);

    invite.and.returnValues('DECES', '');
    bouton('Clore le suivi').click();
    await stabiliser();
    const sansNote = http.expectOne(urlApi('/api/suivis/u-1/cloture'));
    expect(sansNote.request.body).toEqual({ motif: 'DECES', note: null });
    sansNote.flush({});
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Suivi clos.');

    invite.and.returnValues('HOSPITALISATION', 'Admis à l’urgence');
    bouton('Clore le suivi').click();
    await stabiliser();
    const avecNote = http.expectOne(urlApi('/api/suivis/u-1/cloture'));
    expect(avecNote.request.body).toEqual({ motif: 'HOSPITALISATION', note: 'Admis à l’urgence' });
    avecNote.flush({});
    await stabiliser();
    expect(modifications).toBe(2);
  });

  it('un transfert à une autre équipe est annoncé ici et signalé au dossier', async () => {
    permissions.add('prise-en-charge.suivis.reattribuer');
    monter();
    http.expectOne(urlApi('/api/organisation/equipes')).flush([{ identifiant: 'e-2', libelle: 'Soins Ouest' }]);
    await lire([], []);
    const equipe = page().querySelector<HTMLSelectElement>('#equipe-transfert')!;
    equipe.value = 'e-2';
    equipe.dispatchEvent(new Event('change'));
    const motif = page().querySelector<HTMLTextAreaElement>('#motif-transfert')!;
    motif.value = 'Déménagement';
    motif.dispatchEvent(new Event('input'));
    page().querySelector('ts-transfert-de-suivi form')!.dispatchEvent(new Event('submit'));
    http.expectOne(urlApi('/api/suivis/u-1/equipe')).flush({});
    await stabiliser();
    expect(page().querySelector('[role="status"]')?.textContent).toBe('Suivi transféré à l\'équipe Soins Ouest.');
    expect(modifications).toBe(1);
  });
});
