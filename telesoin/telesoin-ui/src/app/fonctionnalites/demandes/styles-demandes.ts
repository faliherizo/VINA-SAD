/**
 * Mise en page commune aux écrans des demandes (ADR-0029) : listes en cartes, formulaires dans le flux
 * de la page — aucun panneau ne recouvre la liste —, cibles d'au moins 44 px, texte qui se coupe plutôt
 * que de déborder à 390 px.
 */
export const STYLES_DES_DEMANDES = `
  .ts-carte + .ts-carte {
    margin-top: var(--ts-espace-5);
  }

  .liste {
    list-style: none;
    margin: 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: var(--ts-espace-2);
  }

  .ligne {
    display: flex;
    flex-wrap: wrap;
    gap: var(--ts-espace-2) var(--ts-espace-4);
    align-items: flex-start;
    justify-content: space-between;
    padding: var(--ts-espace-4);
    border: 1px solid var(--ts-bordure);
    border-radius: var(--ts-rayon-m);
    background: var(--ts-surface);
    min-width: 0;
  }

  .ligne__principal {
    flex: 1 1 16rem;
    min-width: 0;
  }

  .ligne__titre {
    margin: 0 0 var(--ts-espace-1);
    font-weight: var(--ts-graisse-forte);
    overflow-wrap: anywhere;
  }

  .ligne__titre a {
    display: inline-flex;
    align-items: center;
    min-height: 44px;
  }

  .ligne__meta,
  .vide,
  .aide {
    margin: 0;
    color: var(--ts-texte-attenue);
    font-size: var(--ts-taille-s);
    overflow-wrap: anywhere;
  }

  .signal {
    font-weight: var(--ts-graisse-forte);
    color: var(--ts-texte);
  }

  .filtres {
    display: flex;
    flex-wrap: wrap;
    gap: var(--ts-espace-2);
    margin: 0 0 var(--ts-espace-4);
    padding: 0;
    list-style: none;
  }

  .filtres .ts-bouton[aria-pressed='true'] {
    border-color: var(--ts-accent);
    box-shadow: inset 0 -3px 0 var(--ts-accent);
    font-weight: var(--ts-graisse-forte);
  }

  .barre {
    display: flex;
    flex-wrap: wrap;
    gap: var(--ts-espace-2);
    align-items: flex-end;
    margin-bottom: var(--ts-espace-4);
  }

  .formulaire {
    display: grid;
    gap: var(--ts-espace-3);
    flex: 1 1 100%;
    padding: var(--ts-espace-4);
    margin: var(--ts-espace-3) 0;
    border: 1px dashed var(--ts-bordure-forte);
    border-radius: var(--ts-rayon-m);
    background: var(--ts-surface-attenuee);
    min-width: 0;
  }

  .grille {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr));
    gap: var(--ts-espace-3);
    min-width: 0;
  }

  .champ {
    display: flex;
    flex-direction: column;
    gap: var(--ts-espace-1);
    flex: 1 1 14rem;
    min-width: 0;
  }

  .champ > label {
    font-size: var(--ts-taille-s);
    font-weight: var(--ts-graisse-moyenne);
  }

  .champ textarea {
    min-height: 5rem;
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    gap: var(--ts-espace-2);
  }

  .proprietes {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr));
    gap: var(--ts-espace-3) var(--ts-espace-5);
    margin: 0;
  }

  .proprietes div {
    min-width: 0;
  }

  .proprietes dt {
    font-size: var(--ts-taille-s);
    color: var(--ts-texte-attenue);
  }

  .proprietes dd {
    margin: 0;
    overflow-wrap: anywhere;
  }

  /* Plans issus de la demande (ADR-0124) : chaque lien, seul sur sa ligne, est une cible de 44 px (WCAG 2.5.8). */
  .plans-issus {
    margin: 0;
    padding-left: var(--ts-espace-4);
  }

  .plans-issus a {
    display: inline-flex;
    align-items: center;
    min-height: 44px;
  }

  .commentaires {
    margin: var(--ts-espace-2) 0 0;
    padding-left: var(--ts-espace-4);
    font-size: var(--ts-taille-s);
    overflow-wrap: anywhere;
  }

  .ts-tableau td,
  .ts-tableau th {
    overflow-wrap: anywhere;
  }
`;
