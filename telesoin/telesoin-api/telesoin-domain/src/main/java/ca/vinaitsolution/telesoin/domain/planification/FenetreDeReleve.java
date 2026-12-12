package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Les jours civils qu'un relevé des horaires couvre, bornes comprises (critère 17.6 du Devis, addenda no 3; ADR-0231)
 * : la veille, pour ce qui vient d'avoir lieu, et les jours planifiés qui suivent.
 *
 * <p>Bornée : un relevé quotidien n'a pas à rapatrier l'historique entier, et une fenêtre démesurée ferait d'un appel
 * régulier une extraction massive. Au-delà, l'export complet (ADR-0089) est l'outil.
 *
 * @param du premier jour couvert, au calendrier de l'établissement
 * @param au dernier jour couvert, au calendrier de l'établissement
 */
public record FenetreDeReleve(LocalDate du, LocalDate au) {

    /** Un trimestre : de quoi couvrir largement la veille et les semaines planifiées. */
    public static final int JOURS_AU_PLUS = 93;

    public FenetreDeReleve {
        if (du == null || au == null) {
            throw new RegleMetierViolee("refus.domaine.planification.fenetre-releve-bornee",
                    "Un relevé des horaires couvre des jours bornés : un premier et un dernier jour.");
        }
        if (au.isBefore(du)) {
            throw new RegleMetierViolee("refus.domaine.planification.fenetre-releve-ordonnee",
                    "Le dernier jour du relevé ({{au}}) précède le premier ({{du}}).",
                    ParametreDeRefus.texte("au", au.toString()), ParametreDeRefus.texte("du", du.toString()));
        }
        if (ChronoUnit.DAYS.between(du, au) + 1 > JOURS_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.planification.fenetre-releve-trop-longue",
                    "Un relevé couvre au plus {{jours}} jours : l'export complet sert au-delà.",
                    ParametreDeRefus.texte("jours", String.valueOf(JOURS_AU_PLUS)));
        }
    }

    /**
     * La fenêtre ordinaire autour d'aujourd'hui.
     *
     * @param joursAvant les jours révolus couverts (la veille : 1)
     * @param joursApres les jours à venir couverts après aujourd'hui
     */
    public static FenetreDeReleve autourDe(LocalDate aujourdHui, int joursAvant, int joursApres) {
        if (joursAvant < 0 || joursApres < 0) {
            throw new RegleMetierViolee("refus.domaine.planification.fenetre-releve-jours-positifs",
                    "Les jours avant et après aujourd'hui se comptent en nombres positifs.");
        }
        return new FenetreDeReleve(aujourdHui.minusDays(joursAvant), aujourdHui.plusDays(joursApres));
    }

    /** Le nombre de jours couverts, bornes comprises. */
    public long jours() {
        return ChronoUnit.DAYS.between(du, au) + 1;
    }
}
