package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SgbdNonPrisEnCharge;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Les contextes de session que l'API connaît, un par SGBD (ADR-0223), comme
 * {@link ca.vinaitsolution.telesoin.infrastructure.sgbd.CatalogueDesDialectes} pour les dialectes. Le SGBD servi est
 * une donnée de configuration; ce catalogue en rend la façon de poser la portée. Cloisonner un SGBD de plus, c'est
 * ajouter son contexte à la liste, sans toucher aux autres.
 */
public final class CatalogueDesContextesDeSession {

    private final Map<Sgbd, ContexteSession> parSgbd;

    public CatalogueDesContextesDeSession(List<ContexteSession> contextes) {
        Map<Sgbd, ContexteSession> index = new EnumMap<>(Sgbd.class);
        for (ContexteSession contexte : contextes) {
            if (index.putIfAbsent(contexte.sgbd(), contexte) != null) {
                throw new IllegalArgumentException("Deux contextes de session pour "
                        + contexte.sgbd().nomDuProduit() + ".");
            }
        }
        this.parSgbd = Collections.unmodifiableMap(index);
    }

    /**
     * Les contextes livrés avec l'API.
     *
     * @param roleApplicatif rôle que PostgreSQL fait endosser à chaque connexion de l'application
     */
    public static CatalogueDesContextesDeSession livres(String roleApplicatif) {
        return new CatalogueDesContextesDeSession(List.of(new ContexteSessionPostgres(roleApplicatif),
                new ContexteSessionSqlServer()));
    }

    /**
     * Le contexte de session de ce SGBD.
     *
     * @throws SgbdNonPrisEnCharge pour un SGBD que le catalogue ne sait pas cloisonner : l'API refuse de démarrer
     *                             plutôt que de servir une base sans cloisonnement
     */
    public ContexteSession pour(Sgbd sgbd) {
        ContexteSession contexte = parSgbd.get(sgbd);
        if (contexte == null) {
            throw new SgbdNonPrisEnCharge(sgbd.nomDeConfiguration());
        }
        return contexte;
    }
}
