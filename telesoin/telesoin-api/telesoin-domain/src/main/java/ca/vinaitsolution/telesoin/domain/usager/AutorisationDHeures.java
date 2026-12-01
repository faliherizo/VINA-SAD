package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Les heures autorisées à un usager en allocation directe — l'AAD, anciennement chèque emploi-service (CES) —, au
 * dossier (addenda 1, Q27 et Q37; critères 7.4 et 8.3; ADR-0174) : tant d'heures par semaine ou par mois, pour un
 * service, pendant une période, selon une décision.
 *
 * <p>Seules les heures <em>autorisées</em> sont représentées. Les heures réellement effectuées restent au Centre de
 * traitement du CES/AAD : elles ne sont ni importées ni versées à I-CLSC (Q27). Cet objet n'a donc aucun champ pour
 * elles, et rien ne le transmet.
 *
 * <p>Une autorisation ne se réécrit pas : une nouvelle décision en <em>remplace</em> une autre, qui reste à
 * l'historique (voir {@link HistoriqueDesAutorisationsDHeures}).
 *
 * @param remplace l'autorisation que celle-ci remplace, s'il y en a une
 */
public record AutorisationDHeures(UUID identifiant, IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                  Termes termes, Decision decision, Optional<UUID> remplace) {

    static final int BESOINS_MAXIMAL = 500;
    static final int REFERENCE_MAXIMALE = 100;
    static final int AUTEUR_MAXIMAL = 128;
    private static final int DECIMALES = 2;

    /** Ce qui est autorisé : combien d'heures, pendant quelle période, pour quoi. */
    public record Termes(HeuresParPeriode heures, Validite validite, Visee visee) {

        public Termes {
            if (heures == null || validite == null || visee == null) {
                throw new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-dit-combien-quand-pour-quoi",
                        "Une autorisation d'heures dit combien d'heures, pendant quelle période et pour quel service.");
            }
        }
    }

    /**
     * Un nombre d'heures par période : 12 heures par semaine, 40 heures par mois. Au quart d'heure près, au centième
     * d'heure au plus; jamais plus que la période n'en compte.
     */
    public record HeuresParPeriode(BigDecimal heures, Periodicite periodicite) {

        public HeuresParPeriode {
            if (heures == null || periodicite == null) {
                throw new RegleMetierViolee("refus.domaine.usager.heures-autorisees-par-periode",
                        "Des heures autorisées se disent en nombre d'heures par semaine ou par mois.");
            }
            if (heures.signum() <= 0 || heures.stripTrailingZeros().scale() > DECIMALES) {
                throw new RegleMetierViolee("refus.domaine.usager.heures-autorisees-positives",
                        "Le nombre d'heures autorisées est positif, au centième d'heure au plus.");
            }
            if (heures.compareTo(periodicite.plafond()) > 0) {
                throw new RegleMetierViolee("refus.domaine.usager.heures-autorisees-au-plus-la-periode",
                        "On n'autorise pas plus d'heures que la période n'en compte.");
            }
            heures = heures.setScale(DECIMALES);
        }
    }

    /**
     * La période de validité de l'autorisation.
     *
     * @param du le premier jour où elle vaut
     * @param au le dernier jour où elle vaut; ouverte si absent
     */
    public record Validite(LocalDate du, Optional<LocalDate> au) {

        public Validite {
            if (du == null) {
                throw new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-dit-depuis-quand",
                        "Une autorisation d'heures dit à partir de quel jour elle vaut.");
            }
            au = au == null ? Optional.empty() : au;
            if (au.filter(fin -> fin.isBefore(du)).isPresent()) {
                throw new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-fin-avant-debut",
                        "La fin de l'autorisation ne précède pas son début.");
            }
        }
    }

    /**
     * Ce que visent les heures.
     *
     * @param service le service autorisé (référentiel {@code service-offert} de l'établissement)
     * @param besoins les besoins couverts, en clair : aide au bain, préparation des repas…
     */
    public record Visee(IdentifiantValeur service, Optional<String> besoins) {

        public Visee {
            if (service == null) {
                throw new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-vise-un-service",
                        "Une autorisation d'heures vise un service de la liste de l'établissement.");
            }
            besoins = nettoye(besoins);
            if (besoins.filter(texte -> texte.length() > BESOINS_MAXIMAL).isPresent()) {
                throw new RegleMetierViolee("refus.domaine.usager.besoins-autorises-trop-longs",
                        "Les besoins visés tiennent en 500 caractères.");
            }
        }
    }

    /**
     * La décision qui autorise les heures, et qui l'a inscrite au dossier.
     *
     * @param renduLe   le jour de la décision
     * @param reference le numéro de la décision, s'il y en a un
     * @param par       le compte qui l'a inscrite
     * @param le        l'instant de l'inscription
     */
    public record Decision(LocalDate renduLe, Optional<String> reference, String par, Instant le) {

        public Decision {
            if (renduLe == null) {
                throw new RegleMetierViolee("refus.domaine.usager.decision-d-heures-datee",
                        "Une décision d'heures autorisées porte le jour où elle a été rendue.");
            }
            if (par == null || par.isBlank() || par.length() > AUTEUR_MAXIMAL || le == null) {
                throw new RegleMetierViolee("refus.domaine.usager.decision-d-heures-auteur-instant",
                        "Une autorisation d'heures nomme qui l'a inscrite, et quand.");
            }
            reference = nettoye(reference);
            if (reference.filter(texte -> texte.length() > REFERENCE_MAXIMALE).isPresent()) {
                throw new RegleMetierViolee("refus.domaine.usager.reference-de-decision-trop-longue",
                        "La référence de la décision tient en 100 caractères.");
            }
        }
    }

    public AutorisationDHeures {
        if (identifiant == null || usager == null || etablissement == null || termes == null || decision == null) {
            throw new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-nomme-son-usager",
                    "Une autorisation d'heures nomme son usager, son établissement, ses termes et sa décision.");
        }
        remplace = remplace == null ? Optional.empty() : remplace;
        if (remplace.filter(identifiant::equals).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-ne-se-remplace-pas-elle-meme",
                    "Une autorisation d'heures ne se remplace pas elle-même.");
        }
    }

    /** Le texte saisi sans blancs autour; absent s'il est vide. */
    private static Optional<String> nettoye(Optional<String> saisie) {
        return (saisie == null ? Optional.<String>empty() : saisie).map(String::strip).filter(texte -> !texte.isEmpty());
    }
}
