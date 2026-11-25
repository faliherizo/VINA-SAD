/** Mise en forme commune aux deux écrans de la billetterie du soutien (ADR-0105). */
export const STYLES_BILLETTERIE = `
  :host {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: var(--ts-espace-4);
    min-width: 0;
  }

  :host > * {
    min-width: 0;
  }

  /* Une échéance se dit en toutes lettres : la pastille passe à la ligne plutôt que de déborder. */
  .ts-badge {
    white-space: normal;
    max-width: 100%;
    overflow-wrap: anywhere;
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

  .demande {
    display: grid;
    gap: var(--ts-espace-2);
    padding: var(--ts-espace-4);
    border: 1px solid var(--ts-bordure);
    border-radius: var(--ts-rayon-m);
    background: var(--ts-surface);
    min-width: 0;
  }

  .demande__titre {
    display: flex;
    flex-wrap: wrap;
    gap: var(--ts-espace-2);
    align-items: center;
    margin: 0;
    font-size: var(--ts-taille-m);
    font-weight: var(--ts-graisse-forte);
    overflow-wrap: anywhere;
  }

  .demande__meta,
  .vide,
  .aide {
    margin: 0;
    color: var(--ts-texte-attenue);
    font-size: var(--ts-taille-s);
    overflow-wrap: anywhere;
  }

  .demande__texte {
    margin: 0;
    white-space: pre-line;
    overflow-wrap: anywhere;
  }

  .champ {
    display: flex;
    flex-direction: column;
    gap: var(--ts-espace-1);
    min-width: 0;
  }

  /* Un choix aux libellés longs (priorités du Contrat) ne dicte pas la largeur de l'écran. */
  .champ > .ts-champ__controle {
    width: 100%;
    max-width: 100%;
    min-width: 0;
  }

  .actions > .champ {
    flex: 1 1 16rem;
  }

  .champ > label {
    font-size: var(--ts-taille-s);
    font-weight: var(--ts-graisse-moyenne);
  }

  .formulaire {
    display: grid;
    gap: var(--ts-espace-3);
    padding: var(--ts-espace-4);
    border: 1px dashed var(--ts-bordure-forte);
    border-radius: var(--ts-rayon-m);
    background: var(--ts-surface-attenuee);
    min-width: 0;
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
    align-items: flex-end;
  }

  .historique > li {
    padding: var(--ts-espace-2) 0;
    border-top: 1px solid var(--ts-bordure);
    font-size: var(--ts-taille-s);
    overflow-wrap: anywhere;
  }

  .fait__entete {
    margin: 0;
    font-weight: var(--ts-graisse-moyenne);
  }

  .fait__texte {
    margin: 0;
    white-space: pre-line;
  }

  .numero {
    font-family: var(--ts-police-chiffres);
  }
`;
