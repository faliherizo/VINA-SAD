package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesExecutees;
import ca.vinaitsolution.telesoin.domain.route.ReglesDeLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.route.TraceExecutee;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Recueillir le tracé de la route exécutée (critère 6.6 du Devis, ADR-0207) : les positions que l'appareil de
 * l'intervenant a relevées pendant sa tournée, envoyées avec ses saisies au retour du réseau.
 *
 * <p>Le recueil est un réglage de l'établissement, <strong>éteint par défaut</strong> : éteint, l'envoi est refusé et
 * rien n'est gardé. Allumé, seules ses propres positions se reçoivent, minimisées avant d'être gardées
 * ({@link TraceExecutee#minimiser}), rangées au jour de l'établissement; un relevé daté dans l'avenir ou d'un jour
 * déjà oublié est écarté, et chaque envoi oublie les jours passés au-delà de la conservation.
 */
public class RecueillirLaTraceExecutee {

    /** Plus de positions qu'une journée relevée à la minute n'en compte : un lot plus gros n'est pas une tournée. */
    public static final int POSITIONS_PAR_LOT_MAXIMUM = 2_000;

    private final DepotTracesExecutees traces;
    private final CalendrierDesEtablissements calendrier;
    private final Function<IdentifiantEtablissement, ReglesDeLaTraceExecutee> regles;

    public RecueillirLaTraceExecutee(DepotTracesExecutees traces, CalendrierDesEtablissements calendrier,
                                     Function<IdentifiantEtablissement, ReglesDeLaTraceExecutee> regles) {
        this.traces = traces;
        this.calendrier = calendrier;
        this.regles = regles;
    }

    /**
     * @param recues      positions reçues de l'appareil
     * @param conservees  positions gardées après minimisation; un renvoi n'en garde aucune de plus
     */
    public record VueRecueil(int recues, int conservees) {
    }

    @Journalise(ActeJournalise.RECUEILLIR_LA_TRACE_DE_LA_TOURNEE)
    public VueRecueil recueillir(ContexteAutorisation contexte, List<TraceExecutee.Releve> releves) {
        contexte.exigerPermission(SynchroniserLesSaisies.SYNCHRONISER, Role.ROLE_TS_INTERVENANT);
        if (releves == null || releves.isEmpty() || releves.size() > POSITIONS_PAR_LOT_MAXIMUM) {
            throw new RegleMetierViolee("refus.application.tournee.envoyez-positions-de-la-tournee",
                    "Envoyez de 1 à {{maximum}} positions relevées pendant la tournée.",
                    ParametreDeRefus.texte("maximum", String.valueOf(POSITIONS_PAR_LOT_MAXIMUM)));
        }
        ReglesDeLaTraceExecutee enVigueur = regles.apply(contexte.etablissement());
        if (!enVigueur.recueillie()) {
            throw new RegleMetierViolee("refus.application.tournee.trace-route-executee-non-recueillie",
                    "L'établissement ne recueille pas le tracé de la route exécutée : aucune position n'est conservée.");
        }
        Clock horloge = calendrier.horlogeDe(contexte.etablissement());
        LocalDate aujourdHui = LocalDate.now(horloge);
        Instant limite = horloge.instant().plus(OperationDeTerrain.DERIVE_TOLEREE);
        Map<LocalDate, List<TraceExecutee.Releve>> parJour = releves.stream()
                .filter(releve -> releve != null && !releve.releveeA().isAfter(limite))
                .collect(Collectors.groupingBy(releve -> LocalDate.ofInstant(releve.releveeA(), horloge.getZone()),
                        TreeMap::new, Collectors.toList()));
        int conservees = 0;
        for (Map.Entry<LocalDate, List<TraceExecutee.Releve>> jour : parJour.entrySet()) {
            if (enVigueur.conserve(jour.getKey(), aujourdHui)) {
                conservees += traces.ajouter(contexte, contexte.identifiantUtilisateur(), jour.getKey(),
                        TraceExecutee.minimiser(jour.getValue(), enVigueur));
            }
        }
        traces.oublierAvant(contexte, enVigueur.premierJourConserve(aujourdHui));
        return new VueRecueil(releves.size(), conservees);
    }
}
