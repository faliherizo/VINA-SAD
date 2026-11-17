package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Trace d'un acte : qui, quoi, quand, sur quel usager, depuis quel établissement.
 *
 * <p>Fait en écriture seule (décision AD-12). Aucun compteur n'est incrémenté : l'agrégation a lieu à
 * la lecture. C'est plus coûteux à interroger, mais c'est ce qui permet de <strong>recalculer</strong>
 * les indicateurs si l'équipe d'évaluation change la définition de l'intervenant actif — un compteur
 * pré-agrégé ne saurait pas revenir en arrière, et la réponse à la question 9 promet explicitement ce
 * recalcul rétroactif.
 *
 * <p>La <em>provenance</em> n'est renseignée que pour un acte posé depuis un autre établissement que
 * celui dont l'entrée relève : celui de l'exploitation de la plateforme, quand un
 * super-administrateur agit sur cet établissement (DYN-SA-09). L'établissement voit ainsi ce que la
 * plateforme a fait chez lui, sans rien voir de ce qu'elle fait ailleurs.
 */
public record EntreeJournal(
        UUID identifiant,
        IdentifiantEtablissement etablissement,
        String auteur,
        Set<Role> rolesDeLAuteur,
        ActeJournalise acte,
        IdentifiantUsager usagerConcerne,
        Instant survenuA,
        long dureeMillisecondes,
        boolean reussi,
        IdentifiantEtablissement provenance) {

    public EntreeJournal {
        if (identifiant == null) {
            throw new RegleMetierViolee("L'identifiant de l'entrée de journal est obligatoire.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("Une entrée de journal porte toujours son établissement.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("Une entrée de journal porte toujours son auteur.");
        }
        if (acte == null || survenuA == null) {
            throw new RegleMetierViolee("L'acte et son horodatage sont obligatoires.");
        }
        rolesDeLAuteur = rolesDeLAuteur == null ? Set.of() : Set.copyOf(rolesDeLAuteur);
        // La base conserve la microseconde : l'empreinte doit porter sur la date telle qu'elle sera
        // relue, sans quoi une entrée intacte paraîtrait altérée à la vérification (ADR-0013).
        survenuA = survenuA.truncatedTo(ChronoUnit.MICROS);
    }

    /** Acte posé depuis l'établissement même dont l'entrée relève — le cas ordinaire. */
    public EntreeJournal(UUID identifiant, IdentifiantEtablissement etablissement, String auteur,
                         Set<Role> rolesDeLAuteur, ActeJournalise acte, IdentifiantUsager usagerConcerne,
                         Instant survenuA, long dureeMillisecondes, boolean reussi) {
        this(identifiant, etablissement, auteur, rolesDeLAuteur, acte, usagerConcerne, survenuA,
                dureeMillisecondes, reussi, null);
    }

    public static EntreeJournal de(IdentifiantEtablissement etablissement, String auteur,
                                   Set<Role> roles, ActeJournalise acte, IdentifiantUsager usager,
                                   Instant survenuA, long dureeMillisecondes, boolean reussi) {
        return new EntreeJournal(UUID.randomUUID(), etablissement, auteur, roles, acte, usager,
                survenuA, dureeMillisecondes, reussi);
    }

    /**
     * Copie de cette entrée versée au journal de l'établissement visé, qui en devient le
     * propriétaire; l'établissement d'origine en devient la provenance (DYN-SA-09).
     */
    public EntreeJournal reproduitePour(IdentifiantEtablissement vise, UUID nouvelIdentifiant) {
        return new EntreeJournal(nouvelIdentifiant, vise, auteur, rolesDeLAuteur, acte, usagerConcerne,
                survenuA, dureeMillisecondes, reussi, etablissement);
    }

    public Optional<IdentifiantEtablissement> provenanceEventuelle() {
        return Optional.ofNullable(provenance);
    }

    public Optional<IdentifiantUsager> usagerEventuel() {
        return Optional.ofNullable(usagerConcerne);
    }

    /** Un acte compte pour l'activité clinique s'il est clinique et s'il a abouti. */
    public boolean compteCommeActiviteClinique() {
        return acte.estClinique() && reussi;
    }
}
