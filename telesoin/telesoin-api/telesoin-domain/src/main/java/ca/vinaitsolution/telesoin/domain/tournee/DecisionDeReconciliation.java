package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que l'équipe a décidé d'une saisie de terrain en conflit (critère 6.9 du Devis, ADR-0084) : l'appliquer,
 * sous la version du service qu'elle avait sous les yeux, ou l'écarter, motivé. Consignée en ajout seul à côté
 * de la saisie, qui reste telle qu'elle a été reçue : rien ne se perd, rien ne se réécrit.
 *
 * @param reception         la saisie reçue que la décision tranche (son identifiant au journal des opérations)
 * @param versionDuService  version du service rendu sous laquelle la saisie a été appliquée; absente d'un écart
 * @param motif             pourquoi la saisie est écartée; absent d'une application
 */
public record DecisionDeReconciliation(UUID reception, IdentifiantEtablissement etablissement,
                                       IdentifiantUsager usager, Sens sens, Optional<Integer> versionDuService,
                                       Optional<String> motif, String decidePar, Instant decideeA) {

    /** Même borne que la colonne (Liquibase 125). */
    public static final int MOTIF_MAXIMAL = 1000;

    /** Appliquer ou écarter. Énumération technique : ce sont les deux seules issues d'un conflit. */
    public enum Sens {
        /** Rejouée par le module qui tient la donnée, avec les droits de la personne qui décide. */
        APPLIQUEE,
        /** Laissée de côté, avec son motif; la saisie reste lisible au journal des opérations. */
        ECARTEE
    }

    public DecisionDeReconciliation {
        if (reception == null || etablissement == null || usager == null || sens == null || decidePar == null
                || decidePar.isBlank() || decideeA == null) {
            throw new RegleMetierViolee("refus.domaine.tournee.decision-reconciliation-nomme-saisie-etablissement-usager-sens",
                    "Une décision de réconciliation nomme sa saisie, son établissement, son "
                    + "usager, son sens, son auteur et son instant.");
        }
        versionDuService = versionDuService == null ? Optional.empty() : versionDuService;
        motif = motif == null ? Optional.empty() : motif.map(String::strip).filter(texte -> !texte.isEmpty());
        if (sens == Sens.ECARTEE && motif.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.tournee.ecarter-saisie-terrain-exige-motif-intervenant-doit",
                    "Écarter une saisie de terrain exige un motif : l'intervenant doit savoir "
                    + "pourquoi elle n'a pas été retenue.");
        }
        if (sens == Sens.APPLIQUEE && (motif.isPresent() || versionDuService.isEmpty())) {
            throw new RegleMetierViolee("refus.domaine.tournee.saisie-appliquee-sous-version-service-sans-motif",
                    "Une saisie appliquée l'est sous une version du service, et sans motif.");
        }
        if (sens == Sens.ECARTEE && versionDuService.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.tournee.saisie-ecartee-appliquee-sous-aucune-version",
                    "Une saisie écartée n'est appliquée sous aucune version.");
        }
        if (motif.map(String::length).orElse(0) > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.tournee.motif-tient-caracteres",
                    "Le motif tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
    }
}
