/**
 * Mise en page commune aux écrans des horaires (ADR-0033) : la semaine est une liste par jour, jamais
 * une grille qui déborderait à 390 px; les formulaires s'ouvrent dans le flux — aucun panneau ne recouvre
 * la liste —; cibles d'au moins 44 px; le statut d'un jour est écrit en toutes lettres, le trait de
 * couleur ne fait que le redoubler.
 */
export const STYLES_DES_HORAIRES = `
  /* L'en-tête de page et ce qui le suit : sans cet écart, son bouton touchait la carte suivante (ADR-0146). */
  .ts-entete-page {
    margin-bottom: var(--ts-espace-5);
  }

  .ts-carte + .ts-carte {
    margin-top: var(--ts-espace-5);
  }

  .liste,
  .jours,
  .membres {
    list-style: none;
    margin: 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: var(--ts-espace-2);
    min-width: 0;
  }

  .ligne,
  .jour {
    display: flex;
    flex-wrap: wrap;
    gap: var(--ts-espace-2) var(--ts-espace-4);
    align-items: flex-start;
    justify-content: space-between;
    padding: var(--ts-espace-3) var(--ts-espace-4);
    border: 1px solid var(--ts-bordure);
    border-left-width: 4px;
    border-radius: var(--ts-rayon-m);
    background: var(--ts-surface);
    min-width: 0;
  }

  .jour[data-statut='DISPONIBLE'] {
    border-left-color: var(--ts-succes);
  }

  .jour[data-statut='PARTIEL'] {
    border-left-color: var(--ts-vigilance);
    border-left-style: dashed;
  }

  .jour[data-statut='ABSENT'] {
    border-left-color: var(--ts-critique);
    border-left-style: double;
  }

  .ligne__principal {
    flex: 1 1 16rem;
    min-width: 0;
  }

  .ligne__titre,
  .jour__titre {
    margin: 0 0 var(--ts-espace-1);
    font-size: var(--ts-taille-m);
    font-weight: var(--ts-graisse-forte);
    overflow-wrap: anywhere;
  }

  .ligne__meta,
  .vide,
  .aide {
    margin: 0;
    color: var(--ts-texte-attenue);
    font-size: var(--ts-taille-s);
    overflow-wrap: anywhere;
  }

  .statut {
    margin: 0;
    font-weight: var(--ts-graisse-forte);
    overflow-wrap: anywhere;
  }

  .detail {
    margin: var(--ts-espace-1) 0 0;
    overflow-wrap: anywhere;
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

  .formulaire fieldset {
    margin: 0;
    padding: var(--ts-espace-3);
    border: 1px solid var(--ts-bordure);
    border-radius: var(--ts-rayon-m);
    min-width: 0;
  }

  .formulaire legend {
    font-weight: var(--ts-graisse-moyenne);
    padding: 0 var(--ts-espace-1);
  }

  .grille {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(10rem, 1fr));
    gap: var(--ts-espace-3);
    min-width: 0;
  }

  .champ {
    display: flex;
    flex-direction: column;
    gap: var(--ts-espace-1);
    min-width: 0;
  }

  .champ > label {
    font-size: var(--ts-taille-s);
    font-weight: var(--ts-graisse-moyenne);
  }

  .case {
    display: flex;
    align-items: center;
    gap: var(--ts-espace-2);
    min-height: 44px;
  }

  /* La case occupe 44 px de haut, comme toute cible de l'écran; elle se dessine centrée. */
  .case input {
    width: 24px;
    height: 44px;
    margin: 0;
    flex: none;
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    gap: var(--ts-espace-2);
  }

  .totaux {
    margin: 0 0 var(--ts-espace-3);
    overflow-wrap: anywhere;
  }
`;
