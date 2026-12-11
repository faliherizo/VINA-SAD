package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;

/**
 * Retrait daté d'une version publiée (critère 4.10 du Devis, ADR-0032).
 *
 * <p>Retirer n'efface rien : la version reste lisible, et chaque fiche qu'elle a recueillie se relit
 * avec ses libellés d'alors. Le retrait dit seulement qu'à partir d'un instant, elle ne s'offre plus
 * à une nouvelle saisie. Retirer la version en vigueur retire donc l'outil, sans faire revivre en
 * silence une version antérieure; republier le rend de nouveau disponible.
 *
 * <p>Un retrait se date au présent ou à l'avenir — jamais dans le passé, ce qui ferait paraître
 * irrégulières des fiches remplies de bonne foi —, porte un motif, et ne se reprend pas : il est
 * consigné en ajout seul.
 *
 * @param effectifA instant à partir duquel la version ne s'offre plus
 * @param consigneA instant où le retrait a été décidé
 */
public record RetraitDeVersion(String code, int numeroVersion, IdentifiantEtablissement etablissement,
                               Instant effectifA, Instant consigneA, String auteur, String motif) {

    /** Tolérance d'horloge entre le poste qui date le retrait et le serveur qui le consigne. */
    private static final Duration TOLERANCE = Duration.ofMinutes(5);

    public RetraitDeVersion {
        if (code == null || code.isBlank() || numeroVersion < 1 || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.retrait-designe-version-publiee-etablissement",
                    "Un retrait désigne une version publiée de l'établissement.");
        }
        if (effectifA == null || consigneA == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.retrait-date", "Un retrait est daté.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.retrait-toujours-imputable",
                    "Un retrait est toujours imputable.");
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.retrait-dit-pourquoi-version-cesse-etre-offerte",
                    "Un retrait dit pourquoi la version cesse d'être offerte : le motif est "
                    + "obligatoire.");
        }
        motif = motif.trim();
        if (motif.length() > 500) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.motif-retrait-tient-500-caracteres",
                    "Le motif d'un retrait tient en 500 caractères.");
        }
    }

    /** Décide un retrait, effectif maintenant ou à la date choisie. */
    public static RetraitDeVersion decider(VersionQuestionnaire version, IdentifiantEtablissement etablissement,
                                           Instant effectifA, String auteur, String motif, Instant maintenant) {
        return decider(new VersionRetiree(version.code(), version.numeroVersion(), etablissement), effectifA, auteur,
                motif, maintenant);
    }

    /**
     * Ce qu'un retrait désigne : une version d'un outil clinique versionné de l'établissement — formulaire ou
     * gabarit de note (US-615, ADR-0219), qui suivent la même règle de retrait.
     */
    public record VersionRetiree(String code, int numeroVersion, IdentifiantEtablissement etablissement) {
    }

    /** Décide le retrait d'une version d'outil, effectif maintenant ou à la date choisie. */
    public static RetraitDeVersion decider(VersionRetiree version, Instant effectifA, String auteur, String motif,
                                           Instant maintenant) {
        Instant effectif = effectifA == null ? maintenant : effectifA;
        if (effectif.isBefore(maintenant.minus(TOLERANCE))) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.retrait-date-passe-fiches-deja-remplies-avec",
                    "Un retrait ne se date pas dans le passé : les fiches déjà remplies avec "
                    + "cette version l'ont été régulièrement.");
        }
        return new RetraitDeVersion(version.code(), version.numeroVersion(), version.etablissement(), effectif,
                maintenant, auteur, motif);
    }

    /** Ce retrait vise-t-il cette version de cet outil ? */
    public boolean vise(String codeVise, int numeroVise) {
        return code.equals(codeVise) && numeroVersion == numeroVise;
    }

    /** La version est-elle retirée à cet instant ? */
    public boolean estEffectifA(Instant instant) {
        return !instant.isBefore(effectifA);
    }
}
