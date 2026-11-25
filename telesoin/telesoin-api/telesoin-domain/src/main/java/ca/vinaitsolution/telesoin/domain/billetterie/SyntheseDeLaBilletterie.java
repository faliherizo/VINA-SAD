package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Le soutien d'une période au rapport d'exploitation (Devis 13.8; ADR-0105) : les demandes ouvertes pendant la
 * période, leur nombre par priorité (toutes, à zéro s'il le faut), celles que la supervision a ouvertes, et le
 * respect des délais de prise en charge et de résolution, jugés à l'instant de la question.
 */
public record SyntheseDeLaBilletterie(FenetreTemporelle periode, List<BilletDeSoutien> billets,
                                      Map<PrioriteDeSoutien, Long> parPriorite, long nonQualifiees,
                                      long ouvertesParLaSupervision, IndicateursDeDelai priseEnCharge,
                                      IndicateursDeDelai resolution) {

    public SyntheseDeLaBilletterie {
        billets = List.copyOf(billets);
        parPriorite = Collections.unmodifiableMap(new EnumMap<>(parPriorite));
    }

    /** La synthèse des demandes ouvertes pendant la période, parmi celles données. */
    public static SyntheseDeLaBilletterie de(FenetreTemporelle periode, List<BilletDeSoutien> candidats,
                                             ReglesDuSoutien regles, Instant maintenant) {
        List<BilletDeSoutien> billets = candidats.stream().filter(billet -> periode.contient(billet.ouvertA()))
                .toList();
        Map<PrioriteDeSoutien, Long> parPriorite = new EnumMap<>(Arrays.stream(PrioriteDeSoutien.values())
                .collect(Collectors.toMap(Function.identity(), priorite -> 0L)));
        billets.forEach(billet -> billet.priorite().ifPresent(priorite -> parPriorite.merge(priorite, 1L, Long::sum)));
        List<EcheancesDuBillet> echeances = billets.stream().map(billet -> regles.evaluer(billet, maintenant)).toList();
        return new SyntheseDeLaBilletterie(periode, billets, parPriorite,
                billets.stream().filter(billet -> billet.priorite().isEmpty()).count(),
                billets.stream().filter(billet -> billet.incident().isPresent()).count(),
                IndicateursDeDelai.de(echeances.stream().map(EcheancesDuBillet::priseEnCharge).toList()),
                IndicateursDeDelai.de(echeances.stream().map(EcheancesDuBillet::resolution).toList()));
    }
}
