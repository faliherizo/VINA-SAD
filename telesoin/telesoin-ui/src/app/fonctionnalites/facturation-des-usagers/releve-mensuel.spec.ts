import { ComponentFixture, TestBed } from '@angular/core/testing';

import { RELEVE_CLOS, RELEVE_PROVISOIRE } from './donnees-de-test';
import { ReleveMensuelAffiche } from './releve-mensuel';
import { ReleveMensuel } from './service-facturation-des-usagers';

/** Un relevé mensuel, tel que l'exploitation et l'établissement le lisent (US-630). */
describe('Relevé mensuel de facturation des usagers', () => {
  let fixture: ComponentFixture<ReleveMensuelAffiche>;

  function montrer(releve: ReleveMensuel): HTMLElement {
    fixture = TestBed.createComponent(ReleveMensuelAffiche);
    fixture.componentRef.setInput('releve', releve);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  function texte(page: HTMLElement): string {
    return page.textContent?.replace(/\s+/g, ' ') ?? '';
  }

  it('montre un relevé provisoire : totaux, effectifs, types, et l’alerte du volume', () => {
    const page = montrer(RELEVE_PROVISOIRE);
    expect(texte(page)).toContain('Provisoire — le mois n’est pas clos');
    expect(texte(page)).toContain('Année 1 du contrat · grille de prix version 2 · licences par usager');
    expect(texte(page)).toContain('55.00 $');
    expect(texte(page)).toContain('Long terme (item 11)');
    expect(texte(page)).toContain('Court terme (item 12)');
    expect(texte(page)).toContain('12 %');
    expect(texte(page)).toContain('Seuil d’alerte dépassé');
    expect(texte(page)).toContain('Dans le volume');
    expect(page.querySelector('code')).toBeNull();
  });

  it('montre un relevé clos : empreinte vérifiée, avoirs paginés', () => {
    const page = montrer(RELEVE_CLOS);
    expect(texte(page)).toContain('Clos le');
    expect(page.querySelector('code')?.textContent).toBe('a'.repeat(64));
    expect(texte(page)).toContain('Empreinte vérifiée');
    expect(texte(page)).toContain('Usager hospitalisé');
    expect(texte(page)).toContain('52.50 $');
    expect(page.querySelector('ts-pagination')).not.toBeNull();
  });

  it('signale une empreinte altérée, un mois clos sans avoir, et un relevé sans montant', () => {
    const altere: ReleveMensuel = {
      ...RELEVE_CLOS,
      cloture: { ...RELEVE_CLOS.cloture!, integre: false },
      avoirs: [],
    };
    let page = montrer(altere);
    expect(texte(page)).toContain('Empreinte non concordante');
    expect(texte(page)).toContain('Aucun avoir émis sur ce mois.');

    const sansMontant: ReleveMensuel = {
      ...RELEVE_PROVISOIRE,
      totaux: {
        ...RELEVE_PROVISOIRE.totaux,
        modele: 'UTILISATEURS',
        montantTotal: null,
        courtTerme: { ...RELEVE_PROVISOIRE.totaux.courtTerme, coutUnitaireAnnuel: null, montant: null, volumeAnnuel: null, consommation: null, ecartAuProrata: null },
      },
      montantNet: null,
    };
    page = montrer(sansMontant);
    expect(texte(page)).toContain('licences par utilisateur');
    expect(texte(page)).toContain('Ce relevé ne porte pas de montant');
    expect(texte(page)).toContain('—');
  });
});
