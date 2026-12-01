package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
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
 *
 * <p>La <em>précision</em>, facultative, dit ce que l'acte a produit quand cela compte pour la traçabilité
 * (ADR-0083 : l'empreinte de la clé pour laquelle un export a été chiffré). Elle est scellée avec le reste.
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
        IdentifiantEtablissement provenance,
        String precision) {

    /** Longueur de la colonne qui la reçoit. */
    public static final int PRECISION_MAXIMALE = 255;

    public EntreeJournal {
        if (identifiant == null) {
            throw new RegleMetierViolee("refus.domaine.journal.identifiant-entree-journal-obligatoire",
                    "L'identifiant de l'entrée de journal est obligatoire.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.journal.entree-journal-porte-toujours-etablissement",
                    "Une entrée de journal porte toujours son établissement.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.journal.entree-journal-porte-toujours-auteur",
                    "Une entrée de journal porte toujours son auteur.");
        }
        if (acte == null || survenuA == null) {
            throw new RegleMetierViolee("refus.domaine.journal.acte-horodatage-obligatoires",
                    "L'acte et son horodatage sont obligatoires.");
        }
        if (precision != null && (precision.isBlank() || precision.length() > PRECISION_MAXIMALE)) {
            throw new RegleMetierViolee("refus.domaine.journal.precision-entree-journal-si-donnee-compte-1",
                    "La précision d'une entrée de journal, si elle est donnée, compte de 1 à {{precisionMaximale}} signes.",
                    ParametreDeRefus.texte("precisionMaximale", String.valueOf(PRECISION_MAXIMALE)));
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
                dureeMillisecondes, reussi, null, null);
    }

    /** Acte sans précision, posé depuis l'établissement de provenance s'il est donné (DYN-SA-09). */
    public EntreeJournal(UUID identifiant, IdentifiantEtablissement etablissement, String auteur,
                         Set<Role> rolesDeLAuteur, ActeJournalise acte, IdentifiantUsager usagerConcerne,
                         Instant survenuA, long dureeMillisecondes, boolean reussi,
                         IdentifiantEtablissement provenance) {
        this(identifiant, etablissement, auteur, rolesDeLAuteur, acte, usagerConcerne, survenuA,
                dureeMillisecondes, reussi, provenance, null);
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
                survenuA, dureeMillisecondes, reussi, etablissement, precision);
    }

    /**
     * La même entrée, précisée de ce que l'acte a produit et qu'il faut pouvoir dire sans recoupement — par exemple
     * la clé pour laquelle un export a été chiffré (ADR-0083). Jamais un renseignement de santé.
     */
    public EntreeJournal precisee(String laPrecision) {
        return new EntreeJournal(identifiant, etablissement, auteur, rolesDeLAuteur, acte, usagerConcerne,
                survenuA, dureeMillisecondes, reussi, provenance, laPrecision);
    }

    public Optional<String> precisionEventuelle() {
        return Optional.ofNullable(precision);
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
