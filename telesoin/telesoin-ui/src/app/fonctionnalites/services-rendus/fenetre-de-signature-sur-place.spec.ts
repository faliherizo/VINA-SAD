import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { FenetreDeSignatureSurPlace } from './fenetre-de-signature-sur-place';
import { SessionSurPlace } from './service-services-rendus';

/** La fenêtre de signature de l'usager sur place dans VinaSign (critère 7.6, ADR-0209). */
describe('FenetreDeSignatureSurPlace', () => {
  const ORIGINE = 'https://signer.vinasign.essai';
  const session: SessionSurPlace = { enveloppe: 'env-0001', adresse: `${ORIGINE}/integre/jeton`, origine: ORIGINE,
    expireLe: '2026-12-10T15:05:00Z' };
  let fixture: ComponentFixture<FenetreDeSignatureSurPlace>;
  let signees: string[];
  let abandons: string[];

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    await fixture.whenStable();
  }

  async function creer(lue: SessionSurPlace = session): Promise<void> {
    TestBed.configureTestingModule({ imports: [FenetreDeSignatureSurPlace],
      providers: [provideHttpClient(), provideHttpClientTesting()] });
    fixture = TestBed.createComponent(FenetreDeSignatureSurPlace);
    fixture.componentRef.setInput('session', lue);
    fixture.componentRef.setInput('signataire', 'Louise Tremblay');
    signees = [];
    abandons = [];
    fixture.componentInstance.signee.subscribe((enveloppe) => signees.push(enveloppe));
    fixture.componentInstance.abandonnee.subscribe((enveloppe) => abandons.push(enveloppe));
    fixture.detectChanges();
    await stabiliser();
  }

  /** L'événement natif « close » du dialogue arrive dans une tâche ultérieure. */
  async function attendre(condition: () => boolean): Promise<void> {
    for (let essai = 0; essai < 50 && !condition(); essai++) {
      await stabiliser();
    }
  }

  function element(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function avis(valeur: string): void {
    const iframe = element().querySelector('iframe')!;
    window.dispatchEvent(new MessageEvent('message', { origin: ORIGINE, source: iframe.contentWindow,
      data: { source: 'vinasign', avis: valeur } }));
  }

  afterEach(() => element().querySelector('dialog')?.close());

  it('affiche la session de VinaSign dans un dialogue modal titré, et dit à qui remettre l’appareil', async () => {
    await creer();
    const dialogue = element().querySelector('dialog')!;
    expect(dialogue.open).toBeTrue();
    expect(element().textContent).toContain('Signature sur place avec VinaSign');
    expect(element().textContent).toContain('Remettez l’appareil à Louise Tremblay');
    const iframe = element().querySelector('iframe')!;
    expect(iframe.src).toBe(`${ORIGINE}/integre/jeton`);
    expect(iframe.title).toBe('Signature sur place dans VinaSign');
    avis('ready');
    await stabiliser();
    expect(dialogue.open).toBeTrue();
  });

  it('« signé » : l’enveloppe est rendue à la confirmation, la fenêtre se ferme sans abandon', async () => {
    await creer();
    avis('signed');
    await attendre(() => !element().querySelector('dialog')!.open);
    for (let essai = 0; essai < 5; essai++) {
      await stabiliser();
    }
    expect(signees).toEqual(['env-0001']);
    expect(element().querySelector('dialog')!.open).toBeFalse();
    expect(element().querySelector('iframe')).toBeNull();
    expect(abandons).toEqual([]);
  });

  it('« refusé » : dit en alerte; la fermeture abandonne l’enveloppe une seule fois', async () => {
    await creer();
    avis('declined');
    await stabiliser();
    expect(element().querySelector('[role="alert"]')!.textContent).toContain('La personne a refusé de signer');
    avis('closed');
    await attendre(() => abandons.length > 0);
    element().querySelector('dialog')!.close();
    for (let essai = 0; essai < 5; essai++) {
      await stabiliser();
    }
    expect(abandons).toEqual(['env-0001']);
    expect(signees).toEqual([]);
  });

  it('« erreur » : dite en clair, avec l’autre moyen de signer', async () => {
    await creer();
    avis('error');
    await stabiliser();
    expect(element().textContent).toContain('faites tracer la signature');
    expect(element().querySelector('.conteneur')!.classList).toContain('masque');
  });

  it('fermée par l’intervenant (Échap, croix) : l’enveloppe est abandonnée', async () => {
    await creer();
    element().querySelector('dialog')!.close();
    await attendre(() => abandons.length > 0);
    expect(abandons).toEqual(['env-0001']);
  });

  it('une adresse hors de l’origine configurée n’est pas affichée', async () => {
    await creer({ ...session, adresse: 'https://pirate.essai/integre/jeton' });
    expect(element().querySelector('iframe')).toBeNull();
    expect(element().textContent).toContain('ne vient pas de l’adresse de VinaSign configurée');
  });

  it('détruite en cours de session : l’iframe est retirée', async () => {
    await creer();
    fixture.destroy();
    expect(document.querySelector(`iframe[src="${ORIGINE}/integre/jeton"]`)).toBeNull();
  });
});
