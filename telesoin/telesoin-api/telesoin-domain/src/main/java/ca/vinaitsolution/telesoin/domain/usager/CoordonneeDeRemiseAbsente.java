package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La fiche ne porte pas la coordonnée qu'exige le canal choisi (US-644, ADR-0244). Le refus ne propose jamais d'en
 * saisir une à la volée : la coordonnée se corrige à la fiche, par le geste qui la journalise.
 */
public final class CoordonneeDeRemiseAbsente extends RegleMetierViolee {

    private CoordonneeDeRemiseAbsente(String cle, String gabarit) {
        super(cle, gabarit);
    }

    static CoordonneeDeRemiseAbsente courriel() {
        return new CoordonneeDeRemiseAbsente("refus.domaine.usager.remise-sans-courriel-a-la-fiche",
                "La fiche de l'usager ne porte aucun courriel : inscrivez-le à la fiche, ou choisissez un autre canal.");
    }

    static CoordonneeDeRemiseAbsente telephone() {
        return new CoordonneeDeRemiseAbsente("refus.domaine.usager.remise-sans-telephone-a-la-fiche",
                "La fiche de l'usager ne porte aucun téléphone : inscrivez-le à la fiche, ou choisissez un autre canal.");
    }

    static CoordonneeDeRemiseAbsente procheEnMainPropre() {
        return new CoordonneeDeRemiseAbsente("refus.domaine.usager.remise-du-proche-en-main-propre",
                "L'invitation d'un proche se remet en main propre, par lettre ou à l'écran : "
                        + "la fiche de l'usager ne porte pas ses coordonnées.");
    }
}
