package ca.vinaitsolution.telesoin.domain.journal;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Confronte la chaîne en base aux témoins externes (Devis 16.14, ADR-0115), maillon après maillon.
 *
 * <p>Un témoin de rang inférieur à l'ancre locale atteste d'entrées retirées par une épuration approuvée : il n'a plus
 * rien à quoi se confronter, sauf au rang même de l'ancre, dont l'empreinte doit être celle attestée.
 */
public final class VerificationDesAncrages {

    private final TreeMap<Long, Set<Empreinte>> attendues;
    private final List<EcartDAncrage> ecarts = new ArrayList<>();
    private long dernierRang;

    public VerificationDesAncrages(List<AncrageDuJournal> temoins, TeteDeChaine ancre) {
        this.attendues = temoins.stream().map(AncrageDuJournal::temoin).filter(temoin -> temoin.rang() >= ancre.rang())
                .collect(Collectors.groupingBy(TeteDeChaine::rang, TreeMap::new,
                        Collectors.mapping(TeteDeChaine::empreinte, Collectors.toSet())));
        this.dernierRang = ancre.rang();
        confronter(ancre);
    }

    public void examiner(MaillonDuJournal maillon) {
        dernierRang = maillon.rang();
        confronter(maillon.commeTete());
    }

    /** Les écarts, par rang croissant, une fois tous les maillons examinés. */
    public List<EcartDAncrage> conclure() {
        List<EcartDAncrage> tous = new ArrayList<>(ecarts);
        attendues.keySet().stream().filter(rang -> rang > dernierRang)
                .map(rang -> new EcartDAncrage(rang, EcartDAncrage.Motif.ENTREES_DISPARUES)).forEach(tous::add);
        return List.copyOf(tous);
    }

    private void confronter(TeteDeChaine maillon) {
        Set<Empreinte> attendue = attendues.get(maillon.rang());
        if (attendue != null && !attendue.equals(Set.of(maillon.empreinte()))) {
            ecarts.add(new EcartDAncrage(maillon.rang(), EcartDAncrage.Motif.EMPREINTE_DIFFERENTE));
        }
    }
}
