import { Component, input } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { EcransOuverts } from '../../noyau/ecrans-ouverts';
import { PiecesJointes } from '../dossier-sante/pieces-jointes';
import { ExportDuDossier } from '../fiche-usager/export-du-dossier';
import { OngletDeRenvoi, Renvoi } from './onglet-de-renvoi';
import { OngletDocuments } from './onglet-documents';
import { identifiantDeLEspace, ongletDeLEspace } from './routage-de-l-espace';

@Component({ selector: 'ts-pieces-jointes', template: '<p class="pieces">{{ usager() }} {{ peutDeposer() }}</p>' })
class PiecesJointesFactices {
  readonly usager = input('');
  readonly peutDeposer = input(false);
}

@Component({ selector: 'ts-export-du-dossier', template: '<p class="export">{{ usager() }}</p>' })
class ExportFactice {
  readonly usager = input('');
}

/** US-569 : les onglets qui hébergent les écrans actuels, et le routage qui leur donne l'usager de l'espace. */
describe('Onglets hébergeants de l’espace de l’usager', () => {
  let permissions: Set<string>;
  let ecransOuverts: Set<string>;
  let charger: jasmine.Spy;

  beforeEach(() => {
    permissions = new Set();
    ecransOuverts = new Set();
    charger = jasmine.createSpy('charger').and.resolveTo();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: ContexteUtilisateur,
          useValue: { possedeLaPermission: (permission: string) => permissions.has(permission), possedeUnDes: () => false },
        },
        {
          provide: EcransOuverts,
          useValue: { charger, estVisible: (entree: { chemin: string }) => ecransOuverts.has(entree.chemin) },
        },
      ],
    });
    TestBed.overrideComponent(OngletDocuments, {
      remove: { imports: [PiecesJointes, ExportDuDossier] },
      add: { imports: [PiecesJointesFactices, ExportFactice] },
    });
  });

  describe('Documents', () => {
    function monter(): HTMLElement {
      const fixture = TestBed.createComponent(OngletDocuments);
      fixture.componentRef.setInput('identifiant', 'u-1');
      fixture.detectChanges();
      return fixture.nativeElement as HTMLElement;
    }

    it('réunit les pièces jointes et l’export, chacun sous sa permission', () => {
      permissions = new Set([
        'dossier-sante.pieces-jointes.consulter', 'dossier-sante.pieces-jointes.deposer', 'usager.dossier.exporter',
      ]);
      const page = monter();

      expect(page.querySelector('h2')?.textContent).toBe('Documents');
      expect(page.querySelector('.pieces')?.textContent).toBe('u-1 true');
      expect(page.querySelector('.export')?.textContent).toBe('u-1');
      const carte = page.querySelector('section[aria-labelledby="titre-export-du-dossier"]')!;
      expect(carte.querySelector('h2')?.textContent).toBe('Export du dossier');
      expect(carte.querySelectorAll('.contenu li').length).withContext('contenu de l’archive dit en clair').toBe(4);
      expect(carte.textContent).toContain('consigné au journal des accès');
      expect(page.querySelector('ts-pieces-jointes')!.compareDocumentPosition(carte))
        .withContext('les pièces avant l’export').toBe(Node.DOCUMENT_POSITION_FOLLOWING);
    });

    it('sans dépôt ni export : les pièces en lecture seule', () => {
      permissions = new Set(['dossier-sante.pieces-jointes.consulter']);
      const page = monter();

      expect(page.querySelector('.pieces')?.textContent).toBe('u-1 false');
      expect(page.querySelector('.export')).toBeNull();
    });

    it('l’export seul : aucune pièce demandée', () => {
      permissions = new Set(['usager.dossier.exporter']);
      const page = monter();

      expect(page.querySelector('.pieces')).toBeNull();
      expect(page.querySelector('.export')).not.toBeNull();
    });
  });

  describe('Services et Partenaires', () => {
    function monter(renvoi: Renvoi): HTMLElement {
      const fixture = TestBed.createComponent(OngletDeRenvoi);
      fixture.componentRef.setInput('renvoi', renvoi);
      fixture.detectChanges();
      return fixture.nativeElement as HTMLElement;
    }

    function liens(page: HTMLElement): (string | null)[] {
      return [...page.querySelectorAll('a')].map((lien) => lien.getAttribute('href'));
    }

    it('Services : dit où lire les services de l’usager, parmi les écrans ouverts à la personne', () => {
      ecransOuverts = new Set(['/agenda', '/suivi-des-interventions']);
      const page = monter('services');

      expect(charger).toHaveBeenCalled();
      expect(page.querySelector('h2')?.textContent).toBe('Services et rendez-vous');
      expect(liens(page)).toEqual(['/agenda', '/suivi-des-interventions']);
    });

    it('Partenaires : les mandats et le répertoire, s’ils sont ouverts', () => {
      ecransOuverts = new Set(['/mandats-partenaires', '/partenaires']);
      const page = monter('partenaires');

      expect(page.querySelector('h2')?.textContent).toBe('Partenaires');
      expect(page.textContent).toContain("les partenaires nommés à un plan se lisent dans l'onglet Plans");
      expect([...page.querySelectorAll('a')].map((lien) => lien.textContent?.trim()))
        .toEqual(['Mandats des partenaires', 'Répertoire des partenaires']);
    });
  });

  describe('Routage', () => {
    it('donne à l’onglet l’usager de l’espace, et le relit à chaque navigation', () => {
      const parent = { paramMap: new Map([['identifiant', 'u-1']]) } as unknown as ActivatedRouteSnapshot;
      const resoudre = (route: Partial<ActivatedRouteSnapshot>) =>
        TestBed.runInInjectionContext(() => identifiantDeLEspace(route as ActivatedRouteSnapshot, {} as never));
      expect(resoudre({ parent })).toBe('u-1');
      expect(resoudre({ parent: null })).toBe('');

      const autre = (): string => 'x';
      const onglet = ongletDeLEspace({ path: 'plans', resolve: { autre } });
      expect(onglet.resolve).toEqual({ identifiant: identifiantDeLEspace, autre });
      expect(onglet.runGuardsAndResolvers).toBe('always');
      expect(ongletDeLEspace({ path: 'fiche' }).resolve).toEqual({ identifiant: identifiantDeLEspace });
    });
  });
});
