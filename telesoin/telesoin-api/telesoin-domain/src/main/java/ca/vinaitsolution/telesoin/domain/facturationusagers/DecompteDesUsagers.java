package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * La règle de décompte de la note de prix (entra-id.md, B.2; US-630, ADR-0250), appliquée à un mois.
 *
 * <ul>
 *   <li>un usager est <strong>facturable</strong> s'il a, pendant le mois, au moins un jour de suivi actif;</li>
 *   <li>il compte <strong>une seule fois</strong>, même s'il a plusieurs épisodes; suivi en court et en long terme le
 *       même mois, il compte en long terme;</li>
 *   <li>un épisode sans type déclaré est long terme;</li>
 *   <li>un suivi court terme qui dépasse trois mois devient long terme à partir du mois suivant, et la ligne le dit.</li>
 * </ul>
 */
public final class DecompteDesUsagers {

    private DecompteDesUsagers() {
    }

    /** Le décompte du mois : ses effectifs, et ses facturables triés par usager. */
    public record Decompte(EffectifsDuMois effectifs, List<UsagerFacturable> facturables) {

        public Decompte {
            facturables = List.copyOf(facturables);
        }
    }

    /**
     * @param types type déclaré de chaque épisode; un épisode absent est long terme
     */
    public static Decompte du(MoisDeFacturation mois, List<SuiviDuMois> suivis, Map<UUID, TypeDeSuivi> types) {
        Map<IdentifiantUsager, List<SuiviDuMois>> parUsager = new LinkedHashMap<>();
        suivis.forEach(suivi -> parUsager.computeIfAbsent(suivi.usager(), cle -> new ArrayList<>()).add(suivi));
        int[] effectifs = new int[4];
        List<UsagerFacturable> facturables = new ArrayList<>();
        parUsager.forEach((usager, siens) -> {
            compter(mois, siens, effectifs);
            facturable(mois, usager, siens, types).ifPresent(facturables::add);
        });
        facturables.sort(Comparator.comparing(facturable -> facturable.usager().valeur()));
        int courtTerme = (int) facturables.stream().filter(f -> f.type() == TypeDeSuivi.COURT_TERME).count();
        int bascules = (int) facturables.stream().filter(UsagerFacturable::basculeEnLongTerme).count();
        return new Decompte(new EffectifsDuMois(effectifs[0], effectifs[1], effectifs[2], effectifs[3], courtTerme,
                facturables.size() - courtTerme, bascules), facturables);
    }

    private static void compter(MoisDeFacturation mois, List<SuiviDuMois> siens, int[] effectifs) {
        boolean ouvertAuDebut = siens.stream().anyMatch(suivi -> suivi.estOuvertLe(mois.premierJour()));
        boolean ouvertALaFin = siens.stream().anyMatch(suivi -> suivi.estOuvertLe(mois.dernierJour()));
        effectifs[0] += ouvertAuDebut ? 1 : 0;
        effectifs[1] += !ouvertAuDebut && siens.stream().anyMatch(suivi -> suivi.commenceDans(mois)) ? 1 : 0;
        effectifs[2] += !ouvertALaFin && siens.stream().anyMatch(suivi -> suivi.finitDans(mois)) ? 1 : 0;
        effectifs[3] += ouvertALaFin ? 1 : 0;
    }

    private static Optional<UsagerFacturable> facturable(MoisDeFacturation mois, IdentifiantUsager usager,
                                                                  List<SuiviDuMois> siens,
                                                                  Map<UUID, TypeDeSuivi> types) {
        List<SuiviDuMois> actifs = siens.stream().filter(suivi -> suivi.aUnJourActifDans(mois)).toList();
        if (actifs.isEmpty()) {
            return Optional.empty();
        }
        boolean longTermeDeclare = actifs.stream()
                .anyMatch(suivi -> types.getOrDefault(suivi.episode(), TypeDeSuivi.LONG_TERME) == TypeDeSuivi.LONG_TERME);
        if (longTermeDeclare) {
            return Optional.of(new UsagerFacturable(usager, TypeDeSuivi.LONG_TERME, false));
        }
        boolean bascule = actifs.stream().anyMatch(suivi -> aDepasseLeCourtTerme(suivi, mois));
        return Optional.of(new UsagerFacturable(usager,
                bascule ? TypeDeSuivi.LONG_TERME : TypeDeSuivi.COURT_TERME, bascule));
    }

    /** Un suivi court terme est long terme à partir du mois qui suit celui où il a dépassé trois mois. */
    static boolean aDepasseLeCourtTerme(SuiviDuMois suivi, MoisDeFacturation mois) {
        return mois.estApres(MoisDeFacturation.contenant(TypeDeSuivi.depassementDuCourtTerme(suivi.debut())));
    }
}
