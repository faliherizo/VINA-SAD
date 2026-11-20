/** Mise en forme commune aux deux écrans de la signature (file à décider, règles). */
export const STYLES_SIGNATURES = `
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

  .detail {
    flex: 1 1 100%;
    min-width: 0;
  }

  .formulaire {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(100%, 16rem), 1fr));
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

  .champ--large {
    grid-column: 1 / -1;
  }

  .case {
    display: inline-flex;
    align-items: center;
    gap: var(--ts-espace-1);
    min-height: 44px;
    font-size: var(--ts-taille-s);
  }

  /* La case garde 24 px; la boîte occupe toute la hauteur de la cible (44 px). */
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

  .versions {
    margin: 0;
    padding-left: var(--ts-espace-5);
    font-size: var(--ts-taille-s);
    overflow-wrap: anywhere;
  }
`;
