package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.FenetreDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.PageDeReleve;

/**
 * La fenêtre et la page d'un relevé des horaires quand le client ne les précise pas (critère 17.6; ADR-0231) : une
 * donnée de configuration de la plateforme ({@code telesoin.releve.*}), jamais une constante du cas d'utilisation.
 *
 * @param joursAvant les jours révolus couverts (la veille par défaut)
 * @param joursApres les jours à venir couverts après aujourd'hui
 * @param taille     les rendez-vous par page
 */
public record ReglagesDuReleve(int joursAvant, int joursApres, int taille) {

    public static final ReglagesDuReleve PAR_DEFAUT = new ReglagesDuReleve(1, 14, 1000);

    public ReglagesDuReleve {
        if (joursAvant < 0 || joursApres < 0 || joursAvant + joursApres + 1 > FenetreDeReleve.JOURS_AU_PLUS
                || taille < 1 || taille > PageDeReleve.TAILLE_MAXIMALE) {
            throw new RegleMetierViolee("refus.application.planification.reglages-releve-invalides",
                    "Les réglages du relevé des horaires sont hors bornes : jours positifs, fenêtre et page "
                    + "bornées.");
        }
    }
}
