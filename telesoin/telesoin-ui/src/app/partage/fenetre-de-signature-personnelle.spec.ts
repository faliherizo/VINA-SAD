import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { FenetreDeSignaturePersonnelle } from './fenetre-de-signature-personnelle';
import { VueDeLaSession, VueDuDocument } from './service-signatures';

/** La fenêtre de signature personnelle dans VinaSign (critère 4.8, ADR-0126). */
describe('FenetreDeSignaturePersonnelle', () => {
  const ORIGINE = 'https://signer.vinasign.essai';
  const adresse = urlApi('/api/signatures/usagers/u1/documents/version-de-plan/p-v2/signature-personnelle/env-0001');
  const session: VueDeLaSession = { enveloppe: 'env-0001', etape: 'SIGNATURE', adresse: `${ORIGINE}/integre/jeton`,
    origine: ORIGINE, expireLe: '2026-11-26T15:05:00Z' };
  let fixture: ComponentFixture<FenetreDeSignaturePersonnelle>;
  let serveur: HttpTestingController;
  let conclue: VueDuDocument[];
  let abandons: number;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    await fixture.whenStable();
  }

  async function creer(lue: VueDeLaSession = session): Promise<void> {
    TestBed.configureTestingModule({ imports: [FenetreDeSignaturePersonnelle],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FenetreDeSignaturePersonnelle);
    fixture.componentRef.setInput('usager', 'u1');
    fixture.componentRef.setInput('type', 'version-de-plan');
    fixture.componentRef.setInput('document', 'p-v2');
    fixture.componentRef.setInput('session', lue);
    conclue = [];
    abandons = 0;
    fixture.componentInstance.conclue.subscribe((vue) => conclue.push(vue));
    fixture.componentInstance.abandonnee.subscribe(() => abandons++);
    fixture.detectChanges();
    await stabiliser();
  }

  /** L'événement natif « close » du dialogue arrive dans une tâche ultérieure : on attend la requête qu'il déclenche. */
  async function requete(url: string) {
    for (let essai = 0; essai < 50; essai++) {
      const trouvees = serveur.match(url);
      if (trouvees.length > 0) {
        return trouvees[0];
      }
      await stabiliser();
    }
    throw new Error(`Requête attendue : ${url}`);
  }

  function element(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function avis(valeur: string): void {
    const iframe = element().querySelector('iframe')!;
    window.dispatchEvent(new MessageEvent('message', { origin: ORIGINE, source: iframe.contentWindow,
      data: { source: 'vinasign', avis: valeur } }));
  }

  afterEach(() => {
    serveur.verify();
    element().querySelector('dialog')?.close();
  });

  it('affiche la session de VinaSign dans un dialogue modal titré', async () => {
    await creer();
    const dialogue = element().querySelector('dialog')!;
    expect(dialogue.open).toBeTrue();
    expect(element().textContent).toContain('Signer avec VinaSign');
    expect(element().querySelector('iframe')!.src).toBe(`${ORIGINE}/integre/jeton`);
    expect(element().querySelector('iframe')!.title).toBe('Signature du document dans VinaSign');
    avis('ready');
    await stabiliser();
    expect(dialogue.open).toBeTrue();
  });

  it('« signé » : le serveur consigne l’acte, puis la fenêtre se ferme sans abandon', async () => {
    await creer();
    avis('signed');
    await stabiliser();
    expect(element().textContent).toContain('consignation en cours');
    serveur.expectOne(`${adresse}/conclusion`).flush({ etat: 'SIGNE' });
    await stabiliser();
    expect(conclue.length).toBe(1);
    expect(element().querySelector('dialog')!.open).toBeFalse();
    for (let essai = 0; essai < 10; essai++) {
      await stabiliser();
    }
    serveur.expectNone(`${adresse}/annulation`);
    expect(abandons).toBe(0);
  });

  it('consignation refusée par le serveur : erreur dite, l’enveloppe est abandonnée à la fermeture', async () => {
    await creer();
    avis('signed');
    serveur.expectOne(`${adresse}/conclusion`).flush({}, { status: 409, statusText: 'Conflit' });
    await stabiliser();
    expect(element().textContent).toContain('n’a pas abouti');
    expect(element().querySelector('[role="alert"]')).not.toBeNull();
    element().querySelector('dialog')!.close();
    (await requete(`${adresse}/annulation`)).flush(null);
    await stabiliser();
    expect(abandons).toBe(1);
  });

  it('« refusé » puis fermeture : rien n’est consigné, l’abandon est tenté même s’il échoue', async () => {
    await creer();
    avis('declined');
    await stabiliser();
    expect(element().textContent).toContain('Vous avez refusé de signer');
    avis('closed');
    (await requete(`${adresse}/annulation`)).flush({}, { status: 409, statusText: 'Conflit' });
    await stabiliser();
    expect(abandons).toBe(1);
    expect(conclue.length).toBe(0);
  });

  it('« erreur » : dite en clair', async () => {
    await creer();
    avis('error');
    await stabiliser();
    expect(element().textContent).toContain('n’a pas abouti');
  });

  it('une adresse hors de l’origine configurée n’est pas affichée', async () => {
    await creer({ ...session, adresse: 'https://pirate.essai/integre/jeton' });
    expect(element().querySelector('iframe')).toBeNull();
    expect(element().textContent).toContain('ne provient pas de l’adresse de VinaSign configurée');
  });
});
