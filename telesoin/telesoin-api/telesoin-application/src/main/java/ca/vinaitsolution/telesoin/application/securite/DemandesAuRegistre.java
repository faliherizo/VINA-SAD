package ca.vinaitsolution.telesoin.application.securite;

import ca.vinaitsolution.telesoin.domain.securite.Circonstances;
import ca.vinaitsolution.telesoin.domain.securite.EtatDeLaMesure;
import ca.vinaitsolution.telesoin.domain.securite.EvenementDeSecuriteInvalide;
import ca.vinaitsolution.telesoin.domain.securite.PeriodeDeSurvenance;
import ca.vinaitsolution.telesoin.domain.securite.PersonnesConcernees;
import ca.vinaitsolution.telesoin.domain.securite.RenseignementsVises;
import ca.vinaitsolution.telesoin.domain.securite.RubriqueDuSignalement;
import ca.vinaitsolution.telesoin.domain.securite.RubriquesDuSignalement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Ce que l'exploitation et l'organisme saisissent au registre des événements de sécurité (FONC-S08). */
public final class DemandesAuRegistre {

    private DemandesAuRegistre() {
    }

    /**
     * @param priseDeConnaissance facultative : maintenant si elle est omise — elle peut précéder
     *                            l'ouverture (un courriel lu la veille), jamais la suivre
     */
    public record DemandeDOuverture(String titre, Instant priseDeConnaissance) {
    }

    /**
     * Signalement initial (10.23.05 b) : rubriques i), ii), iii), v), et les mesures de la rubrique vi)
     * connues à ce moment.
     *
     * @param personnes         v) nombre de personnes concernées, au besoin approximatif
     * @param personnesAuQuebec v) dont résidant au Québec
     */
    public record DemandeDeSignalement(String renseignementsVises, String raisonSiInconnus, String circonstances,
                                       String cause, LocalDate survenuDu, LocalDate survenuAu,
                                       boolean periodeApproximative, Integer personnes, Integer personnesAuQuebec,
                                       boolean nombresApproximatifs, List<DemandeDeMesure> mesures) {

        RubriquesDuSignalement rubriques() {
            if (personnes == null || personnesAuQuebec == null) {
                throw new EvenementDeSecuriteInvalide("refus.application.securite.rubrique-nombre-personnes-concernees-parmi-elles-celles",
                        "Rubrique v) : le nombre de personnes concernées et, parmi elles, celles qui résident au "
                        + "Québec — au besoin approximatifs.");
            }
            return new RubriquesDuSignalement(new RenseignementsVises(renseignementsVises, raisonSiInconnus),
                    new Circonstances(circonstances, cause),
                    new PeriodeDeSurvenance(survenuDu, survenuAu, periodeApproximative),
                    new PersonnesConcernees(personnes, personnesAuQuebec, nombresApproximatifs));
        }

        List<DemandeDeMesure> mesuresInitiales() {
            return mesures == null ? List.of() : mesures;
        }
    }

    /** Rubrique vi) et 10.23.05 a i) : une mesure prise ou envisagée, et sa date. */
    public record DemandeDeMesure(String description, EtatDeLaMesure etat, LocalDate date) {
    }

    /** 10.23.05 a ii) : l'application et l'efficacité d'une mesure inscrite. */
    public record DemandeDeCompteRendu(UUID mesure, String texte) {
    }

    /** 10.23.05 a iii) : une preuve collectée, et où elle est préservée. */
    public record DemandeDePreuve(String description, String conservation) {
    }

    /** 10.23.05 b) : une information additionnelle, sur la rubrique qu'elle précise. */
    public record DemandeDeComplement(RubriqueDuSignalement rubrique, String texte) {
    }

    /** 10.23.05 c) : le rapport post-événement. */
    public record DemandeDeRapport(String causes, String actions, String mesuresDePrevention) {
    }

    public record DemandeDObservation(String texte) {
    }
}
