import { AnnonceDuGeste } from './annonce-du-geste';

describe('Annonce du geste qui change d’adresse', () => {
  it('se prend une fois; un geste sans annonce efface la précédente', () => {
    const annonces = new AnnonceDuGeste();
    expect(annonces.prendre()).toBeUndefined();
    annonces.deposer('Groupe Comité créé.');
    expect(annonces.prendre()).toBe('Groupe Comité créé.');
    expect(annonces.prendre()).toBeUndefined();
    annonces.deposer('Vous avez quitté le groupe.');
    annonces.deposer(undefined);
    expect(annonces.prendre()).toBeUndefined();
  });
});
