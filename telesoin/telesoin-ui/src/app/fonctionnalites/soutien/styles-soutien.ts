/** Mise en forme commune aux deux écrans de l'accès de soutien (établissement et exploitation). */
export const STYLES_SOUTIEN = `
  .ts-carte + .ts-carte {
    margin-top: var(--ts-espace-5);
  }

  .liste,
  .historique {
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

  .ligne--attenuee {
    background: var(--ts-surface-attenuee);
  }

  .ligne__principal {
    flex: 1 1 16rem;
    min-width: 0;
  }

  .ligne__titre {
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

  .formulaire {
    display: grid;
    gap: var(--ts-espace-3);
    flex: 1 1 100%;
    padding: var(--ts-espace-4);
    border: 1px dashed var(--ts-bordure-forte);
    border-radius: var(--ts-rayon-m);
    background: var(--ts-surface-attenuee);
    min-width: 0;
  }

  .cases {
    display: flex;
    flex-wrap: wrap;
    /* 8 px entre deux rangées de cases : à 4 px, deux cases de 44 px se touchaient au retour à la ligne (ADR-0146). */
    gap: var(--ts-espace-2) var(--ts-espace-3);
    margin: 0;
    padding: 0;
    border: 0;
    min-width: 0;
  }

  .cases legend {
    padding: 0;
    margin-bottom: var(--ts-espace-1);
    font-size: var(--ts-taille-s);
    font-weight: var(--ts-graisse-moyenne);
  }

  .case {
    display: inline-flex;
    align-items: center;
    gap: var(--ts-espace-1);
    min-height: 44px;
    font-size: var(--ts-taille-s);
  }

  /* La pastille garde 24 px; la boîte occupe toute la hauteur de la cible (44 px). */
  .case input {
    width: 24px;
    height: 44px;
    margin: 0;
    flex: 0 0 auto;
  }

  .erreur {
    margin: 0;
    color: var(--ts-critique);
    font-size: var(--ts-taille-s);
    font-weight: var(--ts-graisse-moyenne);
  }

  .actions {
    display: flex;
    flex-wrap: wrap;
    gap: var(--ts-espace-2);
  }

  .historique > li {
    padding: var(--ts-espace-2) 0;
    border-top: 1px solid var(--ts-bordure);
    font-size: var(--ts-taille-s);
    overflow-wrap: anywhere;
  }

  .valeurs {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    gap: var(--ts-espace-1) var(--ts-espace-3);
    margin: 0;
    font-size: var(--ts-taille-s);
  }

  .valeurs dt {
    font-weight: var(--ts-graisse-moyenne);
    overflow-wrap: anywhere;
  }

  .valeurs dd {
    margin: 0;
    overflow-wrap: anywhere;
  }

  .resultat {
    flex: 1 1 100%;
    min-width: 0;
  }
`;
