package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Les heures autorisées d'un usager en allocation directe, lues avec leur historique (addenda 1, Q27; ADR-0174).
 *
 * <p>Rien ne se réécrit : une décision nouvelle <strong>remplace</strong> une autorisation, qui reste lisible, marquée
 * remplacée, et ne vaut plus. Plusieurs autorisations peuvent valoir ensemble, une par service visé.
 */
public final class HistoriqueDesAutorisationsDHeures {

    private static final Comparator<AutorisationDHeures> PLUS_RECENTE_D_ABORD = Comparator
            .comparing((AutorisationDHeures autorisation) -> autorisation.termes().validite().du())
            .thenComparing(autorisation -> autorisation.decision().le())
            .thenComparing(AutorisationDHeures::identifiant).reversed();

    private final List<Ligne> lignes;

    private HistoriqueDesAutorisationsDHeures(List<Ligne> lignes) {
        this.lignes = List.copyOf(lignes);
    }

    /** Où en est une autorisation, un jour donné. */
    public enum Etat {
        /** Remplacée par une décision plus récente : lisible, sans valoir. */
        REMPLACEE,
        /** Sa période n'est pas commencée. */
        A_VENIR,
        /** Elle vaut ce jour-là. */
        EN_VIGUEUR,
        /** Sa période est finie. */
        ECHUE
    }

    /**
     * Une autorisation lue dans l'historique.
     *
     * @param remplaceePar l'autorisation qui l'a remplacée, s'il y en a une
     */
    public record Ligne(AutorisationDHeures autorisation, Optional<UUID> remplaceePar) {

        /** L'état de l'autorisation ce jour-là. */
        public Etat etatLe(LocalDate jour) {
            if (remplaceePar.isPresent()) {
                return Etat.REMPLACEE;
            }
            AutorisationDHeures.Validite validite = autorisation.termes().validite();
            if (jour.isBefore(validite.du())) {
                return Etat.A_VENIR;
            }
            return validite.au().filter(jour::isAfter).isPresent() ? Etat.ECHUE : Etat.EN_VIGUEUR;
        }
    }

    /** L'historique de ces autorisations, dans n'importe quel ordre. */
    public static HistoriqueDesAutorisationsDHeures de(Collection<AutorisationDHeures> autorisations) {
        Map<UUID, UUID> remplacements = new HashMap<>();
        for (AutorisationDHeures autorisation : autorisations) {
            autorisation.remplace().ifPresent(remplacee -> remplacements.put(remplacee, autorisation.identifiant()));
        }
        return new HistoriqueDesAutorisationsDHeures(autorisations.stream().sorted(PLUS_RECENTE_D_ABORD)
                .map(autorisation -> new Ligne(autorisation,
                        Optional.ofNullable(remplacements.get(autorisation.identifiant())))).toList());
    }

    /** Les autorisations, la plus récente d'abord, remplacées comprises. */
    public List<Ligne> lignes() {
        return lignes;
    }

    /** Les autorisations qui valent ce jour-là. */
    public List<AutorisationDHeures> enVigueurLe(LocalDate jour) {
        return lignes.stream().filter(ligne -> ligne.etatLe(jour) == Etat.EN_VIGUEUR).map(Ligne::autorisation).toList();
    }

    /**
     * L'autorisation qu'une nouvelle décision remplace : elle doit être au dossier de l'usager, et ne pas être déjà
     * remplacée — sinon deux décisions prétendraient la suivre.
     */
    public AutorisationDHeures exigerRemplacable(UUID remplacee) {
        Ligne ligne = lignes.stream().filter(une -> une.autorisation().identifiant().equals(remplacee)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-a-remplacer-inconnue",
                        "L'autorisation à remplacer n'est pas au dossier de cet usager."));
        if (ligne.remplaceePar().isPresent()) {
            throw new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-deja-remplacee",
                    "Cette autorisation est déjà remplacée : remplacez la plus récente.");
        }
        return ligne.autorisation();
    }
}
