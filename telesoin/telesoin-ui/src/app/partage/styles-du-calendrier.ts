/**
 * Styles du calendrier à la semaine (ADR-0199), partagés par l'agenda et les horaires.
 *
 * <p>Deux mises en page pour un même balisage, choisies par la largeur <strong>du calendrier</strong> (requête de
 * conteneur), non par celle de la fenêtre : le même écran peut être à l'étroit à côté d'un panneau ouvert.
 *
 * <ul>
 *   <li>À l'étroit (moins de 52 rem : téléphone, tablette) : un jour sous l'autre, ses plages en liste. Sept
 *       colonnes de moins de 100 px ne se liraient pas — un nom n'y tient plus —, et la liste ne fait jamais défiler la page de côté (WCAG 1.4.10).</li>
 *   <li>Au large : la grille horaire — gouttière des heures, une colonne par jour, rangée « Toute la journée »,
 *       plages placées à leur heure et rangées en voies quand elles se chevauchent. Les colonnes partagent les
 *       rangées de la grille (sous-grille) : l'en-tête d'un jour plus long à écrire ne décale pas les heures.</li>
 * </ul>
 *
 * <p>Les positions viennent de propriétés personnalisées (--haut, --hauteur-plage, --voie, --voies) que seule la
 * mise en page large lit : à l'étroit, elles restent sans effet, et rien n'a à les « annuler ».
 */
export const STYLES_DU_CALENDRIER = `
  .calendrier {
    container-type: inline-size;
    min-width: 0;
  }

  .calendrier__defilement {
    min-width: 0;
  }

  .calendrier__grille {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: var(--ts-espace-3);
  }

  .calendrier__gouttiere {
    display: none;
  }

  .calendrier__colonne {
    min-width: 0;
    padding: var(--ts-espace-3);
    border: 1px solid var(--ts-bordure);
    border-radius: var(--ts-rayon-m);
    background: var(--ts-surface);
  }

  .calendrier__colonne--tiretee {
    border: 2px dashed var(--ts-bordure-forte);
  }

  .calendrier__titre {
    margin: 0;
    font-size: var(--ts-taille-m);
    overflow-wrap: anywhere;
  }

  .calendrier__precision {
    display: block;
    overflow-wrap: anywhere;
    font-size: var(--ts-taille-s);
    font-weight: var(--ts-graisse-normale);
    color: var(--ts-texte-attenue);
  }

  .calendrier__entiere,
  .calendrier__plages {
    list-style: none;
    margin: var(--ts-espace-2) 0 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: var(--ts-espace-2);
  }

  .calendrier__entiere:empty,
  .calendrier__plages:empty {
    display: none;
  }

  .calendrier__plage {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 2px;
    box-sizing: border-box;
    width: 100%;
    min-height: ${44}px;
    padding: var(--ts-espace-2) var(--ts-espace-3);
    border: 1px solid var(--ts-accent-contour);
    border-left: 4px solid var(--ts-accent);
    border-radius: var(--ts-rayon-s);
    background: var(--ts-accent-doux);
    color: var(--ts-texte);
    font: inherit;
    text-align: left;
    overflow-wrap: anywhere;
  }

  button.calendrier__plage {
    cursor: pointer;
  }

  button.calendrier__plage:focus-visible {
    outline: 3px solid var(--ts-texte);
    outline-offset: 1px;
  }

  .calendrier__plage[aria-current='true'] {
    outline: 3px solid var(--ts-accent-fort);
    outline-offset: 1px;
  }

  /* Ce qui n'est pas une intervention ordinaire se distingue par le trait, et toujours par un mot écrit. */
  .calendrier__plage--tiretee {
    border: 2px dashed var(--ts-bordure-forte);
    background: var(--ts-surface);
  }

  .calendrier__plage--absence {
    border-color: var(--ts-critique);
    border-left-style: double;
    background: var(--ts-surface-attenuee);
  }

  .calendrier__plage--barree .calendrier__principal {
    text-decoration: line-through;
  }

  .calendrier__principal {
    font-weight: var(--ts-graisse-forte);
  }

  .calendrier__secondaire {
    font-size: var(--ts-taille-s);
  }

  .calendrier__vide {
    margin: var(--ts-espace-2) 0 0;
    color: var(--ts-texte-attenue);
    font-size: var(--ts-taille-s);
  }

  @container (min-width: 52rem) {
    /*
     * Référence des éléments positionnés : un texte réservé aux lecteurs d'écran, placé en absolu, échappait au
     * défilement et élargissait la page entière (WCAG 1.4.10).
     */
    .calendrier__defilement {
      position: relative;
      overflow-x: auto;
    }

    .calendrier__grille {
      grid-template-columns: 3.5rem var(--gabarit, repeat(var(--colonnes), minmax(0, 1fr)));
      grid-template-rows: auto auto auto;
      gap: 0;
    }

    .calendrier__gouttiere {
      display: block;
      position: relative;
      grid-column: 1;
      grid-row: 3;
      height: var(--hauteur);
    }

    .calendrier__repere {
      position: absolute;
      top: var(--haut);
      right: var(--ts-espace-2);
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      line-height: 1;
    }

    .calendrier__colonne {
      display: grid;
      grid-row: 1 / span 3;
      grid-template-rows: subgrid;
      padding: 0;
      border: 0;
      border-left: 1px solid var(--ts-bordure);
      border-radius: 0;
      background: transparent;
    }

    .calendrier__colonne--tiretee {
      border: 0;
      border-left: 2px dashed var(--ts-bordure-forte);
    }

    .calendrier__entete {
      padding: 0 var(--ts-espace-2) var(--ts-espace-2);
    }

    .calendrier__titre {
      font-size: var(--ts-taille-s);
      overflow-wrap: break-word;
    }

    .calendrier__entiere {
      margin: 0;
      padding: 0 2px var(--ts-espace-2);
      gap: 2px;
    }

    .calendrier__entiere:empty,
    .calendrier__plages:empty {
      display: block;
    }

    .calendrier__plages {
      position: relative;
      display: block;
      margin: 0;
      height: var(--hauteur);
      border-top: 1px solid var(--ts-bordure);
      background: repeating-linear-gradient(
        to bottom,
        transparent 0 calc(var(--pixels-par-heure) - 1px),
        var(--ts-bordure) calc(var(--pixels-par-heure) - 1px) var(--pixels-par-heure)
      );
    }

    /*
     * La durée fixe la hauteur minimale d'un bloc, non sa hauteur (WCAG 1.4.12) : sous un espacement de texte
     * agrandi, un nom qui ne tient plus sur une ligne passe à la suivante et le bloc s'allonge, au lieu d'être
     * rogné ou réduit à des points de suspension. Allongé, il passe devant ses voisins au survol et au focus.
     */
    .calendrier__plages > li {
      position: absolute;
      top: var(--haut);
      left: calc(var(--voie) * 100% / var(--voies) + 2px);
      width: calc(100% / var(--voies) - 4px);
      min-height: var(--hauteur-plage);
    }

    .calendrier__plages > li:hover,
    .calendrier__plages > li:focus-within {
      z-index: 1;
    }

    .calendrier__plages .calendrier__plage {
      min-height: inherit;
      padding: 2px var(--ts-espace-2);
      font-size: var(--ts-taille-s);
      line-height: 1.35;
    }

    .calendrier__plages .calendrier__principal,
    .calendrier__plages .calendrier__heure {
      max-width: 100%;
      overflow-wrap: anywhere;
    }

    /* Le reste se lit au panneau, et toujours par les lecteurs d'écran : masqué à l'œil seulement. */
    /* Une plage brève n'a la place que d'une ligne : son heure se lit à la gouttière, et reste dite aux lecteurs d'écran. */
    .calendrier__plage--breve {
      justify-content: center;
    }

    .calendrier__plages .calendrier__secondaire,
    .calendrier__plage--breve .calendrier__heure,
    .calendrier__redondant,
    .calendrier__vide {
      position: absolute;
      width: 1px;
      height: 1px;
      margin: -1px;
      padding: 0;
      overflow: hidden;
      clip: rect(0 0 0 0);
      white-space: nowrap;
      border: 0;
    }
  }
`;
