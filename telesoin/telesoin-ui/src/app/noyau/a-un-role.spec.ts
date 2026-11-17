import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { AUnRole } from './a-un-role';
import { ContexteUtilisateur } from './contexte-utilisateur';

/**
 * Directive d'affichage selon les habilitations.
 *
 * <p>Confort d'interface, jamais mesure de sécurité : l'autorisation réelle est vérifiée par le
 * serveur à chaque appel. Ce qu'elle protège est autre chose, et cela compte tout autant —
 * <strong>ne pas proposer ce que le serveur refusera</strong>. Un bouton offert puis refusé fait
 * conclure à une panne, non à un manque de droit.
 *
 * <p>Sa particularité tient à la réaction au changement : la directive du socle d'origine ne se
 * corrigeait pas si les habilitations changeaient en cours de session. Celle-ci le fait, et c'est
 * ce comportement-là qui mérite un essai — il ne se voit sur aucun écran tant que rien ne change.
 */
@Component({
  standalone: true,
  imports: [AUnRole],
  template: `<button *tsAUnRole="['ROLE_TS_INTERVENANT']">Prendre en charge</button>`,
})
class HoteDEssai {}

describe('Affichage selon les habilitations', () => {
  const intervenante = {
    identifiant: 'inf.tremblay',
    nomAffichage: 'Louise Tremblay',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Santé Québec Capitale-Nationale',
    roles: ['ROLE_TS_INTERVENANT'] as const,
  };

  function monter() {
    const fixture = TestBed.createComponent(HoteDEssai);
    fixture.detectChanges();
    return {
      fixture,
      contexte: TestBed.inject(ContexteUtilisateur),
      boutonVisible: () => fixture.nativeElement.querySelector('button') !== null,
    };
  }

  it('cache la commande à qui n’a pas le rôle', () => {
    const { boutonVisible } = monter();

    expect(boutonVisible()).toBeFalse();
  });

  it('la montre à qui l’a', () => {
    const { fixture, contexte, boutonVisible } = monter();

    contexte.definir({ ...intervenante, roles: [...intervenante.roles] });
    fixture.detectChanges();

    expect(boutonVisible()).toBeTrue();
  });

  it('la retire lorsque l’habilitation disparaît en cours de session', () => {
    /*
     * C'est la différence avec la directive d'origine, et elle ne se voit sur aucun écran tant que
     * rien ne change. Une session close ou des rôles révisés laissaient auparavant à l'écran des
     * commandes que le serveur refusait déjà.
     */
    const { fixture, contexte, boutonVisible } = monter();
    contexte.definir({ ...intervenante, roles: [...intervenante.roles] });
    fixture.detectChanges();
    expect(boutonVisible()).toBeTrue();

    contexte.effacer();
    fixture.detectChanges();

    expect(boutonVisible()).toBeFalse();
  });

  it('ne recrée pas la vue à chaque passage lorsque rien ne change', () => {
    // Recréer le contenu ferait perdre le focus et l'état des champs qu'il contient — défaut
    // invisible sur un bouton, sensible dès qu'il s'agit d'un formulaire.
    const { fixture, contexte } = monter();
    contexte.definir({ ...intervenante, roles: [...intervenante.roles] });
    fixture.detectChanges();

    const premier = fixture.nativeElement.querySelector('button');
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('button')).toBe(premier);
  });
});
