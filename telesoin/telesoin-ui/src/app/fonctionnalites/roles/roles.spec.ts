import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Roles } from './roles';

/**
 * Écran des rôles (US-204) : les rôles de départ ne font que se renommer (ADR-0108); un rôle personnalisé se
 * compose de permissions groupées par module, s'attribue, se retire, se désactive.
 */
describe('Écran des rôles', () => {
  let fixture: ComponentFixture<Roles>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;

  const racine = urlApi('/api/administration/roles');
  const permissions = ['identite.roles.administrer', 'referentiel.referentiels.administrer'];
  const depart = { id: 'r1', code: 'INTERVENANT', libelle: 'Intervenant', permissions: [], actif: true, deDepart: true, comptes: [] };
  const liaison = {
    id: 'r2',
    code: 'LIAISON',
    libelle: 'Liaison',
    permissions: ['referentiel.referentiels.administrer'],
    actif: true,
    deDepart: false,
    comptes: ['inf.tremblay'],
  };

  async function repondre(roles: object[] = [depart, liaison]): Promise<void> {
    await fixture.whenStable();
    http.match(racine).forEach((r) => r.flush(roles));
    http.match(`${racine}/permissions`).forEach((r) => r.flush(permissions));
    http.match(`${racine}/incompatibilites`).forEach((r) => r.flush([]));
    http.match(`${racine}/groupes-du-fournisseur`).forEach((r) => r.flush([]));
    http.match(`${racine}/propositions`).forEach((r) => r.flush([]));
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [Roles], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Roles);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    await repondre();
  });

  afterEach(() => http.verify());

  it('critère 18.8 : exporte la matrice des rôles en CSV, et passe les permissions à la séparation des tâches', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const creation = spyOn(URL, 'createObjectURL').and.returnValue('blob:matrice');
    const revocation = spyOn(URL, 'revokeObjectURL');
    const clic = spyOn(HTMLAnchorElement.prototype, 'click');
    const bouton = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].find((candidat) =>
      candidat.textContent?.includes('Exporter la matrice'),
    )!;
    bouton.click();
    http.expectOne(`${racine}/matrice`).flush(new Blob(['Module,Permission']));
    await new Promise((resolution) => setTimeout(resolution, 0));
    expect(creation).toHaveBeenCalled();
    expect(clic).toHaveBeenCalled();
    expect(revocation).toHaveBeenCalledWith('blob:matrice');
    expect(succes).toHaveBeenCalledWith('Matrice exportée', jasmine.stringContaining('matrice-des-roles.csv'));
    expect(texte()).toContain('Séparation des tâches');
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('#incompatibilite-une option').length).toBe(3);

    const echec = ecran['exporterLaMatrice']() as Promise<void>;
    http.expectOne(`${racine}/matrice`).flush(new Blob(['refus']), { status: 403, statusText: 'Interdit' });
    await echec;
    expect(succes).toHaveBeenCalledTimes(1);
    expect((ecran['exportEnCours'] as unknown as () => boolean)()).toBeFalse();
  });

  it('montre les rôles de départ sans autre action que le renommage, les rôles personnalisés avec leurs titulaires', () => {
    expect(texte()).toContain('Rôle de départ');
    expect(texte()).toContain('inf.tremblay');
    expect(texte()).not.toContain('Modifier — Intervenant');
    expect(texte()).toContain('Modifier — Liaison');
  });

  it('compose un rôle : code en majuscules, permissions groupées par module, envoi complet', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    ecran['ouvrirLaCreation']();
    fixture.detectChanges();
    expect(texte()).toContain('referentiel');
    expect(texte()).toContain('identite');

    const champ = document.createElement('input');
    champ.value = 'stagiaire';
    ecran['saisirLeCode'](champ as never);
    expect(champ.value).toBe('STAGIAIRE');
    (ecran['libelle'] as unknown as { set(v: string): void }).set('Stagiaire');
    ecran['cocher']('referentiel.referentiels.administrer' as never, true as never);
    ecran['cocher']('identite.roles.administrer' as never, true as never);
    ecran['cocher']('identite.roles.administrer' as never, false as never);

    const envoi = ecran['enregistrer']() as Promise<void>;
    const requete = http.expectOne((r) => r.method === 'POST' && r.url === racine);
    expect(requete.request.body).toEqual({
      code: 'STAGIAIRE',
      libelle: 'Stagiaire',
      permissions: ['referentiel.referentiels.administrer'],
    });
    requete.flush({});
    await repondre();
    await envoi;
    expect(succes).toHaveBeenCalledWith('Rôle enregistré', '« Stagiaire » compte 1 permission(s).');
  });

  it('critère 1.2 (ADR-0108) : renomme un rôle de départ par PUT, ses permissions renvoyées telles quelles', async () => {
    expect(texte()).toContain('Renommer — Intervenant');
    expect(texte()).not.toContain('Renommer — Liaison');
    const avecPermissions = { ...depart, permissions: ['identite.roles.administrer'] };
    ecran['ouvrirLeRenommage'](avecPermissions as never);
    fixture.detectChanges();
    expect(texte()).toContain('Renommer un rôle de départ');
    expect(texte()).toContain('Seul le libellé change');
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('fieldset.groupe').length)
      .withContext('aucune permission à cocher')
      .toBe(0);
    (ecran['libelle'] as unknown as { set(v: string): void }).set('Soins à domicile');

    const envoi = ecran['enregistrer']() as Promise<void>;
    const requete = http.expectOne((r) => r.method === 'PUT');
    expect(requete.request.url).toBe(`${racine}/r1`);
    expect(requete.request.body).toEqual({
      code: 'INTERVENANT',
      libelle: 'Soins à domicile',
      permissions: ['identite.roles.administrer'],
    });
    requete.flush({});
    await repondre();
    await envoi;

    ecran['ouvrirLaCreation']();
    fixture.detectChanges();
    expect(texte()).toContain('Créer un rôle');
    ecran['fermer']();
  });

  it('modifie un rôle par PUT; un refus garde le dialogue ouvert', async () => {
    ecran['ouvrirLaModification'](liaison as never);
    const envoi = ecran['enregistrer']() as Promise<void>;
    const requete = http.expectOne((r) => r.method === 'PUT');
    expect(requete.request.url).toBe(`${racine}/r2`);
    requete.flush({}, { status: 422, statusText: 'Refus' });
    await envoi;
    fixture.detectChanges();
    expect(texte()).toContain('Modifier un rôle');
    ecran['fermer']();
  });

  it('attribue, retire et désactive, en disant ce qui change', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    ecran['ouvrirLAttribution'](liaison as never);
    (ecran['compte'] as unknown as { set(v: string): void }).set('inf.roy');
    const attribution = ecran['attribuer'](liaison as never) as Promise<void>;
    http.expectOne(`${racine}/r2/comptes/inf.roy`).flush({});
    await repondre();
    await attribution;
    expect(succes).toHaveBeenCalledWith('Rôle attribué', '« Liaison » est attribué à inf.roy.');

    const retrait = ecran['retirer'](liaison as never, 'inf.tremblay' as never) as Promise<void>;
    http.expectOne((r) => r.method === 'DELETE').flush({});
    await repondre();
    await retrait;
    expect(succes).toHaveBeenCalledWith('Rôle retiré', '« Liaison » est retiré à inf.tremblay.');

    const desactivation = ecran['basculer'](liaison as never) as Promise<void>;
    http.expectOne(`${racine}/r2/desactivation`).flush({});
    await repondre([depart, { ...liaison, actif: false }]);
    await desactivation;
    expect(texte()).toContain('Désactivé');
    const reactivation = ecran['basculer']({ ...liaison, actif: false } as never) as Promise<void>;
    http.expectOne(`${racine}/r2/reactivation`).flush({});
    await repondre();
    await reactivation;
  });

  it('FONC-T01 : restreint un rôle personnalisé à ses équipes; le rôle de départ dit sa portée', async () => {
    expect(texte()).toContain('Portée : tout l’établissement.');
    const choix = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>('#portee-r2')!;
    expect(choix.labels?.[0]?.textContent).toContain('Portée — Liaison');

    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    choix.value = 'EQUIPE';
    choix.dispatchEvent(new Event('change'));
    const requete = http.expectOne(`${racine}/r2/portee`);
    expect(requete.request.method).toBe('PUT');
    expect(requete.request.body).toEqual({ portee: 'EQUIPE' });
    requete.flush({});
    await repondre([depart, { ...liaison, portee: 'EQUIPE' }]);
    await fixture.whenStable();

    expect(succes).toHaveBeenCalledWith(
      'Portée modifiée',
      '« Liaison » s’exerce désormais sur : les usagers de ses équipes seulement.',
    );
    const relu = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>('#portee-r2')!;
    expect(relu.value).toBe('EQUIPE');
  });

  it('FONC-T05 : l’historique d’un rôle montre ses versions signées et ses attributions', async () => {
    const boutons = [...(fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button')].filter((b) =>
      b.textContent?.includes('Historique'),
    );
    expect(boutons.map((b) => b.textContent?.trim())).toEqual(['Historique — Intervenant', 'Historique — Liaison']);

    boutons[1].click();
    http.expectOne(`${racine}/r2/historique`).flush({
      role: 'r2',
      code: 'LIAISON',
      versions: [
        {
          numero: 2,
          libelle: 'Liaison SAD',
          permissions: ['identite.roles.administrer', 'referentiel.referentiels.administrer'],
          actif: false,
          portee: 'EQUIPE',
          signePar: 'admin.gim',
          signeLe: '2026-11-17T15:00:00Z',
        },
        { numero: 1, libelle: 'Liaison', permissions: [], actif: true, portee: 'ETABLISSEMENT', signePar: 'admin.gim', signeLe: '2026-11-01T15:00:00Z' },
      ],
      mouvements: [
        { compte: 'inf.tremblay', attribution: false, signePar: 'admin.gim', signeLe: '2026-11-17T16:00:00Z' },
        { compte: 'inf.tremblay', attribution: true, signePar: 'admin.gim', signeLe: '2026-11-02T16:00:00Z' },
      ],
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(texte()).toContain('Historique du rôle');
    expect(texte()).toContain('Version 2 — Liaison SAD');
    expect(texte()).toContain('désactivé, les usagers de ses équipes seulement; 2 permissions');
    expect(texte()).toContain('Version 1 — Liaison');
    expect(texte()).toContain('actif, tout l’établissement; 0 permission');
    expect(texte()).toContain('signée par admin.gim');
    expect(texte()).toContain('Retiré à inf.tremblay');
    expect(texte()).toContain('Attribué à inf.tremblay');
    expect(ecran['libelleDePortee']('INCONNUE' as never)).toBe('inconnue');
  });

  it('FONC-T05 : un historique vide le dit; un échec de lecture ne laisse rien ouvert', async () => {
    ecran['ouvrirLHistorique'](depart as never);
    http.expectOne(`${racine}/r1/historique`).flush({ role: 'r1', code: 'INTERVENANT', versions: [], mouvements: [] });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(texte()).toContain('Aucune version publiée.');
    expect(texte()).toContain('Aucune attribution inscrite.');

    const echec = ecran['ouvrirLHistorique'](depart as never) as Promise<void>;
    http.expectOne(`${racine}/r1/historique`).flush('panne', { status: 500, statusText: 'Panne' });
    await echec;
    expect((ecran['historique'] as unknown as () => unknown)()).toBeNull();
  });

  it('n’envoie rien sans compte, et dit l’indisponibilité', async () => {
    (ecran['compte'] as unknown as { set(v: string): void }).set('');
    await ecran['attribuer'](liaison as never);
    http.expectNone((r) => r.method === 'PUT');
    const echec = ecran['basculer'](liaison as never) as Promise<void>;
    http.expectOne(`${racine}/r2/desactivation`).flush({}, { status: 500, statusText: 'Panne' });
    await echec;

    const vide = TestBed.createComponent(Roles);
    vide.detectChanges();
    await vide.whenStable();
    http.match(racine).forEach((r) => r.flush('panne', { status: 503, statusText: 'Indisponible' }));
    http.match(`${racine}/permissions`).forEach((r) => r.flush([]));
    http.match(`${racine}/incompatibilites`).forEach((r) => r.flush([]));
    http.match(`${racine}/groupes-du-fournisseur`).forEach((r) => r.flush([]));
    http.match(`${racine}/propositions`).forEach((r) => r.flush([]));
    await new Promise((resolution) => setTimeout(resolution, 0));
    vide.detectChanges();
    expect((vide.nativeElement as HTMLElement).textContent).toContain('Rôles indisponibles.');
  });

  it('US-629 : seuls les rôles personnalisés actifs se proposent par groupe du fournisseur', () => {
    const proposables = (fixture.componentInstance as unknown as { rolesProposables(): unknown }).rolesProposables();
    expect(proposables).toEqual([{ id: 'r2', libelle: 'Liaison' }]);
  });
});
