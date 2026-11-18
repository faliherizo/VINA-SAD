import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  ChargeDIntervention,
  CompteursDAppels,
  DecompteDeLicences,
  Utilisation as Releve,
  Volumetrie,
} from './service-utilisation';
import { Utilisation } from './utilisation';

/**
 * Utilisation de la plateforme (section 17.3, DYN-09) : l'écran s'ouvre par la permission de la
 * plateforme, qui sert le relevé du journal; chaque compteur complémentaire relève d'un autre module
 * et d'une autre permission, et son refus ne retire que sa section.
 */
describe("Écran de l'utilisation", () => {
  let fixture: ComponentFixture<Utilisation>;
  let http: HttpTestingController;

  const releve: Releve = {
    debut: '2026-11-10T00:00:00Z',
    fin: '2026-11-17T00:00:00Z',
    joursDeReference: 7,
    intervenantsActifs: 12,
    actesCliniques: 340,
    actesTotaux: 512,
    repartition: [
      { acte: 'CONSULTER_DOSSIER', libelle: 'Consultation d’un dossier', clinique: true, occurrences: 40 },
      { acte: 'TRAITER_ALERTE', libelle: 'Traitement d’une alerte', clinique: true, occurrences: 80 },
    ],
    auteurs: [{ auteur: 'inf.tremblay', actesCliniques: 30, actesTotaux: 41 }],
    definitionRetenue: 'Un intervenant est actif s’il a réalisé au moins un acte clinique.',
  };
  const appels: CompteursDAppels = { ouverts: 9, aboutis: 7, manques: 2, dureeTotaleMinutes: 95 };
  const charge: ChargeDIntervention = { nombreDeNotes: 21, dureeTotaleMinutes: 310, usagersRejoints: 14 };
  const licences: DecompteDeLicences = {
    postesOuverts: 20, postesOccupes: 15, postesInutilises: 5, postesSuspendus: 1, joursDeReference: 30,
    definitionRetenue: 'Un poste est occupé si son titulaire s’est connecté.',
  };
  const volumetrie: Volumetrie = {
    usagersUniquesRecrutes: 41, usagersActifsSimultanement: 33, suivisSuspendus: 2, suivisTermines: 5,
    suivisInterrompus: 1, alertesOuvertes: 4, alertesPrioritaires: 1, appareilsTotal: 60, appareilsActifs: 31,
    appareilsEnReserve: 22, appareilsReattribues: 6, appareilsIndisponibles: 3, compteursDeParcDisponibles: true,
  };

  type Reponse = object | 'refus';
  const TOUS_LES_MODULES = ['plateforme', 'identite', 'communication', 'dossier-sante', 'rapports'];

  /** Sert l'offre de modules (FONC-T06), puis les lectures que l'écran a alors lancées. */
  async function repondre(
    reponses: { releve: Reponse; appels: Reponse; charge: Reponse; licences: Reponse; volumetrie?: Reponse },
    modules: readonly string[] | 'panne' = TOUS_LES_MODULES,
  ): Promise<void> {
    await fixture.whenStable();
    const offre = http.expectOne(urlApi('/api/navigation/modules'));
    if (modules === 'panne') {
      offre.flush(null, { status: 503, statusText: 'Indisponible' });
    } else {
      offre.flush(modules);
    }
    await new Promise((resolution) => setTimeout(resolution, 0));
    const servir = (url: string, reponse: Reponse) =>
      http.match((requete) => requete.url === url).forEach((requete) =>
        reponse === 'refus' ? requete.flush(null, { status: 403, statusText: 'Refusé' }) : requete.flush(reponse),
      );
    servir(urlApi('/api/utilisation'), reponses.releve);
    servir(urlApi('/api/appels/compteurs'), reponses.appels);
    servir(urlApi('/api/interventions/charge'), reponses.charge);
    servir(urlApi('/api/utilisation/licences'), reponses.licences);
    servir(urlApi('/api/tableau-bord/volumetrie'), reponses.volumetrie ?? volumetrie);
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent?.replace(/\s+/g, ' ') ?? '';
  }

  function sections(): string[] {
    return Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('section[aria-label]')).map(
      (section) => section.getAttribute('aria-label') ?? '',
    );
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [Utilisation], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Utilisation);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('montre le relevé et chaque compteur quand tout est servi', async () => {
    await repondre({ releve, appels, charge, licences });

    expect(sections()).toEqual([
      "Indicateurs d'utilisation",
      "Charge d'intervention",
      'Appels',
      "Licences d'intervenants",
      "Volumétrie de l'établissement",
      'Répartition des actes',
      'Activité par intervenant',
    ]);
    expect(texte()).not.toContain('Certains compteurs ne sont pas affichés');
    expect(texte()).toContain('inf.tremblay');
  });

  it('garde le relevé et les appels quand la charge d’intervention est refusée (extraction)', async () => {
    await repondre({ releve, appels, charge: 'refus', licences });

    expect(sections()).toContain("Indicateurs d'utilisation");
    expect(sections()).toContain('Appels');
    expect(sections()).not.toContain("Charge d'intervention");
    expect(texte()).toContain('Certains compteurs ne sont pas affichés');
  });

  it('s’ouvre sur le seul relevé pour un rôle personnalisé qui ne porte que la permission de l’écran', async () => {
    await repondre({ releve, appels: 'refus', charge: 'refus', licences: 'refus', volumetrie: 'refus' });

    expect(sections()).toEqual(["Indicateurs d'utilisation", 'Répartition des actes', 'Activité par intervenant']);
    expect(texte()).toContain('Certains compteurs ne sont pas affichés');
    expect(texte()).not.toContain('Utilisation indisponible');
  });

  describe('module non offert (FONC-T06)', () => {
    function demandees(url: string): number {
      return http.match((requete) => requete.url === urlApi(url)).length;
    }

    it('ne demande pas les compteurs d’un module éteint, et ne les annonce pas manquants', async () => {
      await fixture.whenStable();
      http.expectOne(urlApi('/api/navigation/modules')).flush(['plateforme', 'identite']);
      await new Promise((resolution) => setTimeout(resolution, 0));

      expect(demandees('/api/appels/compteurs')).toBe(0);
      expect(demandees('/api/interventions/charge')).toBe(0);
      expect(demandees('/api/tableau-bord/volumetrie')).toBe(0);
      http.expectOne((requete) => requete.url === urlApi('/api/utilisation')).flush(releve);
      http.expectOne(urlApi('/api/utilisation/licences')).flush(licences);
      await new Promise((resolution) => setTimeout(resolution, 0));
      fixture.detectChanges();

      expect(sections()).not.toContain('Appels');
      expect(sections()).not.toContain("Charge d'intervention");
      expect(sections()).not.toContain("Volumétrie de l'établissement");
      expect(sections()).toContain("Licences d'intervenants");
      expect(texte()).not.toContain('Certains compteurs ne sont pas affichés');
    });

    it('un module offert mais refusé par l’habilitation reste annoncé manquant', async () => {
      await repondre({ releve, appels: 'refus', charge, licences }, ['plateforme', 'communication']);

      expect(sections()).not.toContain('Appels');
      expect(texte()).toContain('Certains compteurs ne sont pas affichés');
    });

    it('offre inconnue : tous les compteurs sont demandés, comme avant', async () => {
      await repondre({ releve, appels, charge, licences }, 'panne');

      expect(sections()).toContain('Appels');
      expect(sections()).toContain("Charge d'intervention");
      expect(sections()).toContain("Volumétrie de l'établissement");
    });
  });

  describe('volumétrie de l’établissement (section 12)', () => {
    function section(): HTMLElement | null {
      return (fixture.nativeElement as HTMLElement).querySelector(
        'section[aria-label="Volumétrie de l\'établissement"]',
      );
    }

    function volumetrieAffichee(): string {
      return section()?.textContent?.replace(/\s+/g, ' ') ?? '';
    }

    it('montre les six compteurs exigés, avec le parc rapporté à son total', async () => {
      await repondre({ releve, appels, charge, licences });

      const affichee = volumetrieAffichee();
      expect(affichee).toContain('Usagers recrutés 41');
      expect(affichee).toContain('Usagers suivis 33');
      expect(affichee).toContain('Appareils actifs 31 Sur 60 au parc');
      expect(affichee).toContain('Appareils en réserve 22');
      expect(affichee).toContain('Réattributions 6');
      expect(affichee).toContain('Appareils indisponibles 3');
      expect(texte()).toContain('indépendant de la période choisie');
    });

    it('signale les appareils indisponibles quand il y en a', async () => {
      await repondre({ releve, appels, charge, licences });
      expect(section()?.querySelectorAll('.tuile--saillante').length).toBe(1);
    });

    it('ne signale rien quand aucun appareil n’est indisponible', async () => {
      await repondre({ releve, appels, charge, licences, volumetrie: { ...volumetrie, appareilsIndisponibles: 0 } });
      expect(section()?.querySelectorAll('.tuile--saillante').length).toBe(0);
    });

    it('tait les compteurs du parc quand ils ne sont pas disponibles, sans retirer ceux des usagers', async () => {
      await repondre({
        releve, appels, charge, licences,
        volumetrie: { ...volumetrie, compteursDeParcDisponibles: false },
      });

      const affichee = volumetrieAffichee();
      expect(affichee).toContain('Usagers recrutés 41');
      expect(affichee).not.toContain('Appareils');
    });

    it('un refus retire la seule section de volumétrie et l’annonce manquante', async () => {
      await repondre({ releve, appels, charge, licences, volumetrie: 'refus' });

      expect(sections()).not.toContain("Volumétrie de l'établissement");
      expect(sections()).toContain("Licences d'intervenants");
      expect(texte()).toContain('Certains compteurs ne sont pas affichés');
    });
  });

  it('ne divise pas par zéro quand aucun acte n’a été compté', async () => {
    const sansActe: Releve = {
      ...releve,
      repartition: [{ acte: 'CONSULTER_DOSSIER', libelle: 'Consultation d’un dossier', clinique: true, occurrences: 0 }],
    };
    await repondre({ releve: sansActe, appels, charge, licences });

    const barre = (fixture.nativeElement as HTMLElement).querySelector<HTMLElement>('.acte__remplissage');
    expect(barre?.style.width).toBe('0%');
  });

  it('dit que le relevé est indisponible quand le journal lui-même est refusé', async () => {
    await repondre({ releve: 'refus', appels, charge, licences });

    expect(texte()).toContain('Utilisation indisponible');
    expect(texte()).not.toContain('Certains compteurs ne sont pas affichés');
    expect(sections()).toEqual([]);
  });

  it('relit les sources quand la période change', async () => {
    await repondre({ releve, appels, charge, licences });
    const trente = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button')).find((bouton) =>
      bouton.textContent?.includes('30'),
    );
    trente?.click();
    fixture.detectChanges();
    await new Promise((resolution) => setTimeout(resolution, 0));

    const requete = http.expectOne((r) => r.url === urlApi('/api/utilisation'));
    expect(requete.request.params.get('joursDeReference')).toBe('30');
    requete.flush(releve);
    http.match((r) => r.url !== urlApi('/api/utilisation')).forEach((r) => r.flush(null, { status: 403, statusText: 'Refusé' }));
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    expect(trente?.getAttribute('aria-pressed')).toBe('true');
  });
});
