import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { CLASSE_D_IMPRESSION, RemiseDeLInvitation } from './remise-de-l-invitation';
import { CanalDeRemise, InvitationRemise } from './service-portail-de-l-usager';

function remise(lien: CanalDeRemise, code: CanalDeRemise, valeurs: Partial<InvitationRemise> = {}): InvitationRemise {
  return {
    invitation: {
      identifiant: 'i-1', nature: 'USAGER', etat: 'ACTIVE', emiseA: '2026-12-12T15:00:00Z',
      echeance: '2026-12-15T15:00:00Z', emisePar: 'inf.roy', revoqueeA: null, nomDuProche: null,
    },
    codeDeRemise: 'K7MQ3PXW', lienDActivation: '/activation#jeton=abc', remise: { lien, code }, ...valeurs,
  };
}

@Component({
  imports: [RemiseDeLInvitation],
  template: `
    @if (montree()) {
      <ts-remise-de-l-invitation [remise]="remise()" qui="Rita" (retiree)="retirees = retirees + 1"
                                 (annonce)="annonces.push($event)" />
    }
  `,
})
class Hote {
  readonly remise = signal(remise('EN_PERSONNE', 'EN_PERSONNE'));
  readonly montree = signal(true);
  retirees = 0;
  readonly annonces: string[] = [];
}

const attendre = (ms: number): Promise<void> => new Promise((fin) => setTimeout(fin, ms));

/** US-644 (ADR-0244) : ce qui reste à remettre se montre une fois — code, code QR, lettre —, le reste se dit. */
describe('Remise de l’invitation au portail', () => {
  let fixture: ComponentFixture<Hote>;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const texte = (): string => racine().textContent ?? '';
  const bouton = (libelle: string): HTMLButtonElement | undefined =>
    [...racine().querySelectorAll('button')].find((un) => un.textContent?.trim() === libelle);

  async function monter(valeur: InvitationRemise): Promise<void> {
    fixture = TestBed.createComponent(Hote);
    fixture.componentInstance.remise.set(valeur);
    fixture.detectChanges();
    await attendre(50);
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('à l’écran : le code groupé, le code QR du lien complet et sa consigne', async () => {
    await monter(remise('EN_PERSONNE', 'EN_PERSONNE'));

    expect(racine().querySelector('[data-code]')?.textContent).toBe('K7MQ 3PXW');
    const qr = racine().querySelector<HTMLImageElement>('img[data-qr]')!;
    expect(qr.src).toMatch(/^data:image\/png;base64,/);
    expect(qr.alt).toContain('appareil photo');
    expect(texte()).toContain(`${location.origin}/activation#jeton=abc`);
    expect(texte()).toContain('Montrez le code QR');
    expect(texte()).toContain('Invitation émise pour Rita');
    expect(racine().querySelector('[data-envoye]')).toBeNull();
  });

  it('par lettre : la lettre porte les étapes, le lien, le QR et le code; seule elle s’imprime', async () => {
    await monter(remise('LETTRE', 'LETTRE'));

    const lettre = racine().querySelector('[data-lettre]')!;
    expect(lettre.querySelectorAll('ol li').length).toBe(3);
    expect(lettre.textContent).toContain('K7MQ 3PXW');
    expect(lettre.textContent).toContain('/activation#jeton=abc');
    expect(lettre.querySelector('img')).not.toBeNull();
    expect(texte()).toContain('Imprimez la lettre');

    let classeALImpression = false;
    spyOn(window, 'print').and.callFake(() => {
      classeALImpression = document.body.classList.contains(CLASSE_D_IMPRESSION);
    });
    bouton('Imprimer la lettre')!.click();
    expect(classeALImpression).toBeTrue();
    expect(document.body.classList).not.toContain(CLASSE_D_IMPRESSION);
  });

  it('lien par courriel, code par lettre : le lien se dit parti, la lettre renvoie au courriel', async () => {
    await monter(remise('COURRIEL', 'LETTRE', { lienDActivation: null }));

    expect(racine().querySelector('[data-envoye="lien"]')?.textContent).toContain('parti par courriel');
    expect(racine().querySelector('img[data-qr]')).toBeNull();
    expect(racine().querySelector('[data-lettre]')?.textContent).toContain('Ouvrez le lien reçu par courriel.');
    expect(racine().querySelector('[data-lettre]')?.textContent).not.toContain('activation#jeton');
  });

  it('lien par texto, code en personne : le code seul, à remettre hors du canal du lien', async () => {
    await monter(remise('TEXTO', 'EN_PERSONNE', { lienDActivation: null }));

    expect(racine().querySelector('[data-envoye="lien"]')?.textContent).toContain('parti par texto');
    expect(texte()).toContain('jamais par le canal du lien');
    expect(racine().querySelector('[data-lettre]')?.textContent).toContain('Ouvrez le lien reçu par texto.');
  });

  it('tout parti à distance : rien à montrer, ni à copier, ni à imprimer; le bouton ferme', async () => {
    await monter(remise('COURRIEL', 'TEXTO', { lienDActivation: null, codeDeRemise: null }));

    expect(racine().querySelector('[data-code]')).toBeNull();
    expect(racine().querySelector('[data-lettre]')).toBeNull();
    expect(bouton('Copier le code')).toBeUndefined();
    expect(racine().querySelector('[data-envoye="code"]')?.textContent).toContain('Il ne sera pas affiché');
    bouton('Fermer')!.click();
    expect(fixture.componentInstance.retirees).toBe(1);
  });

  it('l’API tait un champ vide : un lien ou un code absent de la réponse vaut « parti à distance »', async () => {
    const recue = JSON.parse(JSON.stringify(remise('COURRIEL', 'TEXTO',
      { lienDActivation: undefined, codeDeRemise: undefined }))) as InvitationRemise;
    expect('lienDActivation' in recue).toBeFalse();

    await monter(recue);

    expect(racine().querySelector('[data-envoye="lien"]')?.textContent).toContain('parti par courriel');
    expect(racine().querySelector('[data-envoye="code"]')?.textContent).toContain('Il ne sera pas affiché');
    expect(bouton('Fermer')).toBeDefined();
  });

  it('copier annonce le résultat, réussi ou refusé', async () => {
    await monter(remise('EN_PERSONNE', 'EN_PERSONNE'));
    const presse = spyOn(navigator.clipboard, 'writeText').and.resolveTo();

    bouton('Copier le code')!.click();
    await fixture.whenStable();
    expect(presse).toHaveBeenCalledOnceWith('K7MQ3PXW');
    presse.and.rejectWith(new Error('refus'));
    bouton('Copier le code')!.click();
    await attendre(10);

    expect(fixture.componentInstance.annonces).toEqual(['Code copié.',
      "Le code n'a pas pu être copié : recopiez-le à la main."]);
  });

  it('retirée, la remise quitte le document : ni code ni image de code QR n’y restent', async () => {
    await monter(remise('EN_PERSONNE', 'EN_PERSONNE'));
    bouton("J'ai remis l'invitation")!.click();
    expect(fixture.componentInstance.retirees).toBe(1);

    fixture.componentInstance.montree.set(false);
    fixture.detectChanges();

    expect(racine().querySelector('[data-code]')).toBeNull();
    expect(racine().innerHTML).not.toContain('data:image');
    expect(texte()).not.toContain('K7MQ');
  });

  it('un code de longueur inattendue s’affiche tel quel', async () => {
    await monter(remise('EN_PERSONNE', 'EN_PERSONNE', { codeDeRemise: 'ABC' }));

    expect(racine().querySelector('[data-code]')?.textContent).toBe('ABC');
  });
});
