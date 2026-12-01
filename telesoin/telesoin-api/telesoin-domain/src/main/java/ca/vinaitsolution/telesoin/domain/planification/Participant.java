package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Un intervenant assigné à une occurrence (critères 5.3 et 5.8, ADR-0040) : qui l'a assigné, quand, et
 * les avertissements acceptés pour le faire, avec leur motif. Ce consignement est la trace que demande le
 * critère 5.3 : une assignation incompatible a été signalée, et quelqu'un a décidé de passer outre.
 */
public record Participant(String intervenant, String assignePar, Instant assigneA, String motifDAcceptation,
                          List<Conflit> avertissementsAcceptes) {

    static final int MOTIF_MAXIMAL = 512;

    public Participant {
        if (intervenant == null || intervenant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.planification.participant-nomme-son-intervenant",
                    "Un participant nomme son intervenant.");
        }
        if (assignePar == null || assignePar.isBlank() || assigneA == null) {
            throw new RegleMetierViolee("refus.domaine.planification.assignation-nomme-son-auteur-sa-date",
                    "Une assignation nomme son auteur et sa date.");
        }
        intervenant = intervenant.strip();
        avertissementsAcceptes = avertissementsAcceptes == null ? List.of() : List.copyOf(avertissementsAcceptes);
        boolean sansMotif = motifDAcceptation == null || motifDAcceptation.isBlank();
        if (!avertissementsAcceptes.isEmpty() && sansMotif) {
            throw new RegleMetierViolee("refus.domaine.planification.avertissement-accepte-dit-pourquoi-motif",
                    "Un avertissement accepté dit pourquoi : le motif est obligatoire.");
        }
        motifDAcceptation = sansMotif || avertissementsAcceptes.isEmpty() ? null : motifDAcceptation.strip();
        if (motifDAcceptation != null && motifDAcceptation.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.planification.motif-tient-caracteres",
                    "Le motif tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
        if (avertissementsAcceptes.stream().anyMatch(Conflit::estBloquant)) {
            throw new RegleMetierViolee("refus.domaine.planification.conflit-bloquant-accepte",
                    "Un conflit bloquant ne s'accepte pas.");
        }
    }
}
