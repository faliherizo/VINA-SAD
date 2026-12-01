package ca.vinaitsolution.telesoin.domain.usager;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Les milieux de vie déclarés d'un usager, lus en périodes (addenda 1, Q15; ADR-0172).
 *
 * <p>Chaque déclaration vaut depuis son jour, jusqu'à la veille de la déclaration suivante : c'est la période
 * qu'on montre au dossier, et celle où la planification cherche l'adresse d'une intervention. Deux déclarations du
 * même jour ne se superposent pas : la plus récemment déclarée <strong>corrige</strong> l'autre, qui reste à
 * l'historique, marquée remplacée, sans jamais valoir.
 */
public final class HistoriqueDesMilieuxDeVie {

    private static final Comparator<MilieuDeVie> CHRONOLOGIQUE = Comparator.comparing(MilieuDeVie::depuis)
            .thenComparing(milieu -> milieu.declaration().le()).thenComparing(MilieuDeVie::identifiant);

    private final List<Periode> periodes;

    private HistoriqueDesMilieuxDeVie(List<Periode> periodes) {
        this.periodes = List.copyOf(periodes);
    }

    /**
     * Une déclaration lue dans l'historique.
     *
     * @param jusquAu   le dernier jour où elle vaut, si une déclaration plus tardive la suit
     * @param remplacee vrai si une déclaration du même jour, plus récente, l'a corrigée : elle n'a jamais valu
     */
    public record Periode(MilieuDeVie milieu, Optional<LocalDate> jusquAu, boolean remplacee) {

        /** Vraie ce jour-là : non remplacée, commencée, et pas encore suivie d'une autre. */
        public boolean vautLe(LocalDate jour) {
            return !remplacee && !jour.isBefore(milieu.depuis())
                    && jusquAu.map(dernierJour -> !jour.isAfter(dernierJour)).orElse(true);
        }
    }

    /** L'historique de ces déclarations, dans n'importe quel ordre. */
    public static HistoriqueDesMilieuxDeVie de(Collection<MilieuDeVie> declarations) {
        List<MilieuDeVie> ordonnees = declarations.stream().sorted(CHRONOLOGIQUE).toList();
        List<Periode> periodes = new ArrayList<>();
        for (int rang = 0; rang < ordonnees.size(); rang++) {
            periodes.add(periode(ordonnees, rang));
        }
        return new HistoriqueDesMilieuxDeVie(periodes.reversed());
    }

    /** Les périodes, la plus récente d'abord. */
    public List<Periode> periodes() {
        return periodes;
    }

    /** Le milieu où l'usager vit ce jour-là, s'il est déclaré. */
    public Optional<MilieuDeVie> enVigueurLe(LocalDate jour) {
        return periodes.stream().filter(periode -> periode.vautLe(jour)).map(Periode::milieu).findFirst();
    }

    private static Periode periode(List<MilieuDeVie> ordonnees, int rang) {
        MilieuDeVie milieu = ordonnees.get(rang);
        Optional<MilieuDeVie> suivante = rang + 1 < ordonnees.size() ? Optional.of(ordonnees.get(rang + 1))
                : Optional.empty();
        if (suivante.filter(milieu::memeJourQue).isPresent()) {
            return new Periode(milieu, Optional.empty(), true);
        }
        return new Periode(milieu, suivante.map(autre -> autre.depuis().minusDays(1)), false);
    }
}
