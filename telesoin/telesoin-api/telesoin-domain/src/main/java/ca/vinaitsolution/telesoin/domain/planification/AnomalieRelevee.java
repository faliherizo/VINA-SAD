package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * Une anomalie que la veille de l'agenda a relevée pour une équipe (critère 6.7 du Devis, ADR-0117) : en cours ou
 * résolue, et le rang de son apparition. Tant qu'elle dure, son rang ne change pas et elle ne s'annonce pas deux
 * fois; résolue puis revenue à l'identique, elle prend le rang suivant et s'annonce de nouveau.
 *
 * @param empreinte    ce qui la désigne d'un passage à l'autre ({@link AnomaliesDePlanification.Anomalie#empreinte})
 * @param rang         1 à sa première apparition
 * @param resolueLe    quand la veille a cessé de la relever, la dernière fois; vide si ce n'est jamais arrivé
 * @param enCours      vrai tant que chaque passage la relève
 * @param interventionLe début de l'intervention en cause : passé, l'anomalie n'a plus à être suivie
 */
public record AnomalieRelevee(String empreinte, int rang, Optional<Instant> resolueLe, boolean enCours,
                              Instant interventionLe) {

    public AnomalieRelevee {
        resolueLe = resolueLe == null ? Optional.empty() : resolueLe;
        if (empreinte == null || empreinte.isBlank() || interventionLe == null) {
            throw new RegleMetierViolee("refus.domaine.planification.anomalie-relevee-son-empreinte-instant-son",
                    "Une anomalie relevée a son empreinte et l'instant de son intervention.");
        }
        if (rang < 1 || !enCours && resolueLe.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.planification.anomalie-relevee-rang-apparition-resolue-dit",
                    "Une anomalie relevée a un rang d'apparition; résolue, elle dit depuis quand.");
        }
    }

    public static AnomalieRelevee apparue(String empreinte, Instant interventionLe) {
        return new AnomalieRelevee(empreinte, 1, Optional.empty(), true, interventionLe);
    }

    /** L'anomalie est relevée à ce passage : la même si elle durait, une apparition de plus si elle était résolue. */
    public AnomalieRelevee relevee(Instant interventionLe) {
        return new AnomalieRelevee(empreinte, enCours ? rang : rang + 1, resolueLe, true, interventionLe);
    }

    /** L'anomalie n'est plus relevée. */
    public AnomalieRelevee resolue(Instant le) {
        return enCours ? new AnomalieRelevee(empreinte, rang, Optional.of(le), false, interventionLe) : this;
    }

    /**
     * Ce qui distingue l'annonce de cette apparition. Le premier rang garde la forme d'avant : une anomalie déjà
     * annoncée ne l'est pas de nouveau à la mise à niveau.
     */
    public String cle() {
        return rang == 1 ? empreinte : empreinte + ":" + rang;
    }

    /** Un signalement fait à cet instant vaut-il pour cette apparition, plutôt que pour une précédente? */
    public boolean dejaSignalee(Instant le) {
        return resolueLe.map(le::isAfter).orElse(true);
    }
}
