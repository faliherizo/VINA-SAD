package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.DecompteDeLicences;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;

/**
 * Décompte des licences d'intervenants en temps réel — section 12 de l'avis.
 *
 * <p>Cas d'utilisation distinct de {@code ConsulterVolumetrie}, et non un compteur de plus dans le
 * même tableau, pour une raison d'habilitation : la volumétrie clinique est ouverte aux
 * intervenants, alors que le nombre de postes ouverts est une donnée de gestion. Les fondre aurait
 * élargi l'accès de l'une à l'autre par simple effet de bord — l'inverse du refus par défaut.
 */
public class ConsulterLesLicences {

    /**
     * Trente jours : un intervenant en congé ou en rotation de garde ne se connecte pas chaque
     * semaine, et une fenêtre plus courte le porterait absent alors que son poste reste bel et bien
     * occupé.
     */
    public static final Duration PERIODE_PAR_DEFAUT = Duration.ofDays(30);

    private static final Duration PERIODE_MAXIMALE = Duration.ofDays(400);

    private final DepotComptes depotComptes;
    private final Clock horloge;

    public ConsulterLesLicences(DepotComptes depotComptes, Clock horloge) {
        this.depotComptes = depotComptes;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.CONSULTER_LES_LICENCES)
    public DecompteDeLicences executer(ContexteAutorisation contexte, Duration periodeDeReference) {
        contexte.exigerPermission("identite.licences.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION,
                Role.ROLE_TS_ADMINISTRATION);

        Duration periode = periodeDeReference == null ? PERIODE_PAR_DEFAUT : periodeDeReference;
        if (periode.compareTo(PERIODE_MAXIMALE) > 0) {
            throw new RegleMetierViolee("refus.application.identite.periode-reference-peut-depasser-jours",
                    "La période de référence ne peut pas dépasser {{periodeMaximale}} jours.",
                    ParametreDeRefus.texte("periodeMaximale", String.valueOf(PERIODE_MAXIMALE.toDays())));
        }

        return DecompteDeLicences.etablir(
                depotComptes.deLEtablissement(contexte, contexte.etablissement()),
                horloge.instant(),
                periode);
    }
}
