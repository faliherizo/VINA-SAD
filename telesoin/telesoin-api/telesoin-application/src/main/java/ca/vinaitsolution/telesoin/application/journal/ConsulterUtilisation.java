package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Indicateurs d'utilisation de la plateforme (section 17.3 de l'avis).
 *
 * <p>Répond à la question 9 — « comment définissez-vous un intervenant actif ? » — en rendant la
 * définition <strong>paramétrable</strong> plutôt qu'en la figeant. Le document 7 de la réponse
 * propose sept jours glissants et un ensemble d'actes cliniques ; si l'équipe d'évaluation en retient
 * d'autres, les indicateurs se recalculent sur les mêmes faits bruts.
 */
public class ConsulterUtilisation {

    /** Période de référence proposée dans la réponse à l'avis, modifiable par l'appelant. */
    public static final Duration PERIODE_PAR_DEFAUT = Duration.ofDays(7);

    private static final Duration PERIODE_MAXIMALE = Duration.ofDays(400);
    private static final int AUTEURS_MAXIMUM = 50;

    private final DepotJournal depotJournal;
    private final Clock horloge;

    public ConsulterUtilisation(DepotJournal depotJournal, Clock horloge) {
        this.depotJournal = depotJournal;
        this.horloge = horloge;
    }

    public record LigneActe(String acte, String libelle, boolean clinique, long occurrences) {
    }

    public record LigneAuteur(String auteur, long actesCliniques, long actesTotaux) {
    }

    public record Utilisation(Instant debut, Instant fin, long joursDeReference,
                              long intervenantsActifs, long actesCliniques, long actesTotaux,
                              List<LigneActe> repartition, List<LigneAuteur> auteurs,
                              String definitionRetenue) {
    }

    public Utilisation executer(ContexteAutorisation contexte, Duration periodeDeReference) {
        contexte.exigerPermission("plateforme.utilisation.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);

        Duration periode = periodeDeReference == null ? PERIODE_PAR_DEFAUT : periodeDeReference;
        if (periode.isNegative() || periode.isZero()) {
            throw new RegleMetierViolee("refus.application.journal.periode-reference-doit-etre-strictement-positive",
                    "La période de référence doit être strictement positive.");
        }
        if (periode.compareTo(PERIODE_MAXIMALE) > 0) {
            throw new RegleMetierViolee("refus.application.journal.periode-reference-peut-depasser-jours",
                    "La période de référence ne peut pas dépasser {{periodeMaximale}} jours.",
                    ParametreDeRefus.texte("periodeMaximale", String.valueOf(PERIODE_MAXIMALE.toDays())));
        }

        Instant fin = horloge.instant();
        Instant debut = fin.minus(periode);

        Map<ActeJournalise, Long> repartition =
                depotJournal.repartitionParActe(contexte, debut, fin);

        long actesTotaux = repartition.values().stream().mapToLong(Long::longValue).sum();
        long actesCliniques = repartition.entrySet().stream()
                .filter(entree -> entree.getKey().estClinique())
                .mapToLong(Map.Entry::getValue)
                .sum();

        return new Utilisation(
                debut,
                fin,
                periode.toDays(),
                depotJournal.compterAuteursActifs(contexte, debut, fin),
                actesCliniques,
                actesTotaux,
                versLignes(repartition),
                versAuteurs(depotJournal.actesParAuteur(contexte, debut, fin, AUTEURS_MAXIMUM)),
                definition(periode));
    }

    /** La définition est renvoyée avec les chiffres : un indicateur sans sa règle ne s'interprète pas. */
    private String definition(Duration periode) {
        return "Un intervenant est actif s'il a réalisé au moins un acte clinique traçable "
                + "au cours des %d derniers jours.".formatted(periode.toDays());
    }

    private List<LigneActe> versLignes(Map<ActeJournalise, Long> repartition) {
        return repartition.entrySet().stream()
                .map(entree -> new LigneActe(entree.getKey().name(), entree.getKey().libelle(),
                        entree.getKey().estClinique(), entree.getValue()))
                .sorted((gauche, droite) -> Long.compare(droite.occurrences(), gauche.occurrences()))
                .toList();
    }

    private List<LigneAuteur> versAuteurs(List<DepotJournal.CompteurAuteur> compteurs) {
        return compteurs.stream()
                .map(compteur -> new LigneAuteur(compteur.auteur(), compteur.actesCliniques(),
                        compteur.actesTotaux()))
                .toList();
    }
}
