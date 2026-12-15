package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Map;
import java.util.Optional;

/**
 * Quel tenant de la plateforme VHP correspond à quel établissement de Télésoin (US-639, écart G-3).
 *
 * <p>La correspondance est déclarée, jamais devinée d'un nom : un établissement qu'elle ne nomme pas n'est pas contrôlé
 * par VHP. Plusieurs établissements peuvent relever d'un même tenant; un établissement n'en a qu'un.
 */
public record RattachementsVhp(Map<IdentifiantEtablissement, LocataireVhp> parEtablissement) {

    /** Aucun établissement rattaché : VHP ne contrôle rien. */
    public static final RattachementsVhp AUCUN = new RattachementsVhp(Map.of());

    public RattachementsVhp {
        parEtablissement = Map.copyOf(parEtablissement);
    }

    public Optional<LocataireVhp> locataireDe(IdentifiantEtablissement etablissement) {
        return Optional.ofNullable(parEtablissement.get(etablissement));
    }
}
