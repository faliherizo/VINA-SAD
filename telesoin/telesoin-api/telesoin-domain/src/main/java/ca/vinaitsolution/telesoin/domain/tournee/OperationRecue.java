package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Une saisie de terrain reçue et ce qu'il en est advenu, inscrite au journal des opérations (critère 6.9 du
 * Devis, ADR-0050) : c'est ce journal qui rend la synchronisation idempotente, et qui garde la saisie d'un
 * conflit tant qu'elle n'est pas réconciliée.
 *
 * @param usager usager de l'occurrence, s'il est connu : la destruction ciblée d'un usager efface ses lignes
 */
public record OperationRecue(UUID identifiant, Emetteur emetteur, OperationDeTerrain operation,
                             Optional<IdentifiantUsager> usager, Issue issue, Instant recueA) {

    /** Qui a soumis la saisie : l'intervenant, dans son établissement. */
    public record Emetteur(IdentifiantEtablissement etablissement, String intervenant) {

        public Emetteur {
            if (etablissement == null || intervenant == null || intervenant.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.tournee.saisie-terrain-imputable-intervenant-etablissement",
                        "Une saisie de terrain est imputable à un intervenant d'un établissement.");
            }
        }
    }

    /**
     * L'issue, et ce qu'elle retient.
     *
     * @param motif   pourquoi la saisie n'a pas été appliquée; absent si elle l'a été
     * @param tache   tâche de réconciliation ouverte pour un conflit, si elle a pu l'être
     * @param contenu   la saisie en clair, gardée pour la réconciliation : seul un conflit la conserve — une
     *                  saisie appliquée vit déjà au dossier, une saisie refusée n'avait pas d'objet
     * @param rejouable la même saisie sous la forme que la réconciliation rejoue (ADR-0084), encodée par la
     *                  couche application; absente d'un conflit reçu avant elle, qui ne peut alors qu'être écarté
     */
    public record Issue(IssueDeLOperation nature, Optional<String> motif, Optional<UUID> tache,
                        Optional<String> contenu, Optional<String> rejouable) {

        public Issue {
            if (nature == null) {
                throw new RegleMetierViolee("refus.domaine.tournee.issue-saisie-terrain-nommee",
                        "L'issue d'une saisie de terrain est nommée.");
            }
            motif = motif == null ? Optional.empty() : motif.filter(texte -> !texte.isBlank());
            tache = tache == null ? Optional.empty() : tache;
            contenu = contenu == null ? Optional.empty() : contenu.filter(texte -> !texte.isBlank());
            rejouable = rejouable == null ? Optional.empty() : rejouable.filter(texte -> !texte.isBlank());
            if ((nature == IssueDeLOperation.APPLIQUEE) != motif.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.tournee.seule-saisie-non-appliquee-porte-motif-porte",
                        "Seule une saisie non appliquée porte un motif, et elle en porte toujours "
                        + "un.");
            }
            if ((nature == IssueDeLOperation.EN_CONFLIT) != contenu.isPresent()) {
                throw new RegleMetierViolee("refus.domaine.tournee.seul-conflit-conserve-saisie-conserve-toujours",
                        "Seul un conflit conserve la saisie, et il la conserve toujours.");
            }
            if (nature != IssueDeLOperation.EN_CONFLIT && (tache.isPresent() || rejouable.isPresent())) {
                throw new RegleMetierViolee("refus.domaine.tournee.seul-conflit-ouvre-tache-reconciliation-garde-saisie",
                        "Seul un conflit ouvre une tâche de réconciliation et garde sa saisie à "
                        + "rejouer.");
            }
        }

        /** Une issue sans forme rejouable : toute issue reçue avant la réconciliation (ADR-0084). */
        public Issue(IssueDeLOperation nature, Optional<String> motif, Optional<UUID> tache,
                     Optional<String> contenu) {
            this(nature, motif, tache, contenu, Optional.empty());
        }

        public static Issue appliquee() {
            return new Issue(IssueDeLOperation.APPLIQUEE, Optional.empty(), Optional.empty(), Optional.empty());
        }

        public static Issue enConflit(String motif, Optional<UUID> tache, String contenu) {
            return enConflit(motif, tache, contenu, null);
        }

        /** Un conflit qui garde aussi sa saisie sous la forme que la réconciliation rejoue (ADR-0084). */
        public static Issue enConflit(String motif, Optional<UUID> tache, String contenu, String rejouable) {
            return new Issue(IssueDeLOperation.EN_CONFLIT, Optional.ofNullable(motif), tache,
                    Optional.ofNullable(contenu), Optional.ofNullable(rejouable));
        }

        public static Issue refusee(String motif) {
            return new Issue(IssueDeLOperation.REFUSEE, Optional.ofNullable(motif), Optional.empty(),
                    Optional.empty());
        }
    }

    public OperationRecue {
        if (identifiant == null || emetteur == null || operation == null || issue == null || recueA == null) {
            throw new RegleMetierViolee("refus.domaine.tournee.saisie-recue-porte-identifiant-emetteur-saisie-issue",
                    "Une saisie reçue porte son identifiant, son émetteur, sa saisie, son issue "
                    + "et l'instant de réception.");
        }
        usager = usager == null ? Optional.empty() : usager;
    }
}
