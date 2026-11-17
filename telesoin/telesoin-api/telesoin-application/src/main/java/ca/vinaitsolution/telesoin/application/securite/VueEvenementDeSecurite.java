package ca.vinaitsolution.telesoin.application.securite;

import ca.vinaitsolution.telesoin.domain.securite.Complement;
import ca.vinaitsolution.telesoin.domain.securite.CompteRenduDeMesure;
import ca.vinaitsolution.telesoin.domain.securite.EvenementDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.InscriptionAuRegistre;
import ca.vinaitsolution.telesoin.domain.securite.MesureDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.Observation;
import ca.vinaitsolution.telesoin.domain.securite.Preuve;
import ca.vinaitsolution.telesoin.domain.securite.RapportPostEvenement;
import ca.vinaitsolution.telesoin.domain.securite.RubriquesDuSignalement;
import ca.vinaitsolution.telesoin.domain.securite.Signalement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Un événement du registre, tel que le lisent l'exploitation et l'organisme (FONC-S08, Contrat 10.23.05).
 *
 * @param origine                    {@code SAISIE} par l'exploitation, ou {@code DETECTION} qualifiée
 * @param ecartDeSignalementSecondes de la prise de connaissance au signalement, ou à maintenant s'il
 *                                   n'a pas eu lieu — mesuré contre l'exigence « immédiat »
 * @param signalement                {@code null} tant que l'événement n'est pas signalé
 * @param rapport                    {@code null} tant que le rapport post-événement n'est pas produit
 */
public record VueEvenementDeSecurite(String identifiant, String etablissement, String titre, String origine,
                                     Instant priseDeConnaissance, String ouvertPar, Instant ouvertA, String etape,
                                     boolean signale, long ecartDeSignalementSecondes, VueSignalement signalement,
                                     List<VueInscription> inscriptions, VueRapport rapport) {

    /** Rubriques i), ii), iii) et v); iv) est la prise de connaissance, vi) les mesures inscrites. */
    public record VueSignalement(String renseignementsVises, String raisonSiInconnus, String circonstances,
                                 String cause, LocalDate survenuDu, LocalDate survenuAu, boolean periodeApproximative,
                                 int personnes, int personnesAuQuebec, boolean nombresApproximatifs,
                                 String signalePar, Instant signaleA) {

        static VueSignalement de(Signalement signalement) {
            RubriquesDuSignalement rubriques = signalement.rubriques();
            return new VueSignalement(rubriques.renseignements().description(),
                    rubriques.renseignements().raisonSiInconnus(), rubriques.circonstances().description(),
                    rubriques.circonstances().cause(), rubriques.periode().du(), rubriques.periode().au(),
                    rubriques.periode().approximative(), rubriques.personnes().nombre(),
                    rubriques.personnes().dontAuQuebec(), rubriques.personnes().approximatifs(),
                    signalement.signature().auteur(), signalement.signature().a());
        }
    }

    /**
     * Une inscription, quelle que soit sa nature.
     *
     * @param precision rubrique d'un complément, lieu de conservation d'une preuve, état d'une mesure
     * @param mesure    mesure visée par un compte rendu
     */
    public record VueInscription(String identifiant, String nature, String texte, String precision, LocalDate date,
                                 String mesure, String auteur, Instant a) {

        /** Ce qui distingue une nature d'une autre : la précision, la date d'une mesure, la mesure visée. */
        private record Details(String precision, LocalDate date, UUID mesure) {
            static final Details AUCUN = new Details(null, null, null);
        }

        static VueInscription de(InscriptionAuRegistre inscription) {
            return switch (inscription) {
                case MesureDeSecurite mesure -> vue(mesure, "MESURE", mesure.description(),
                        new Details(mesure.echeance().etat().name(), mesure.echeance().date(), null));
                case CompteRenduDeMesure compteRendu -> vue(compteRendu, "COMPTE_RENDU", compteRendu.texte(),
                        new Details(null, null, compteRendu.mesure()));
                case Preuve preuve -> vue(preuve, "PREUVE", preuve.description(),
                        new Details(preuve.conservation(), null, null));
                case Complement complement -> vue(complement, "COMPLEMENT", complement.texte(),
                        new Details(complement.rubrique().name(), null, null));
                case Observation observation -> vue(observation, "OBSERVATION", observation.texte(), Details.AUCUN);
            };
        }

        private static VueInscription vue(InscriptionAuRegistre inscription, String nature, String texte,
                                          Details details) {
            return new VueInscription(inscription.identifiant().toString(), nature, texte, details.precision(),
                    details.date(), details.mesure() == null ? null : details.mesure().toString(),
                    inscription.signature().auteur(), inscription.signature().a());
        }
    }

    public record VueRapport(String causes, String actions, String mesuresDePrevention, String produitPar,
                             Instant produitA) {

        static VueRapport de(RapportPostEvenement rapport) {
            return new VueRapport(rapport.causes(), rapport.actions(), rapport.mesuresDePrevention(),
                    rapport.signature().auteur(), rapport.signature().a());
        }
    }

    public static VueEvenementDeSecurite de(EvenementDeSecurite evenement, Instant maintenant) {
        return new VueEvenementDeSecurite(evenement.identifiant().toString(), evenement.etablissement().code(),
                evenement.ouverture().titre(),
                evenement.ouverture().detectionEventuelle().isPresent() ? "DETECTION" : "SAISIE",
                evenement.ouverture().priseDeConnaissance(), evenement.ouverture().signature().auteur(),
                evenement.ouverture().signature().a(), evenement.etape().name(),
                evenement.delaiDeSignalement().isPresent(), evenement.ecartDeSignalement(maintenant).toSeconds(),
                evenement.suites().signalementEventuel().map(VueSignalement::de).orElse(null),
                evenement.suites().inscriptions().stream().map(VueInscription::de).toList(),
                evenement.suites().rapportEventuel().map(VueRapport::de).orElse(null));
    }
}
