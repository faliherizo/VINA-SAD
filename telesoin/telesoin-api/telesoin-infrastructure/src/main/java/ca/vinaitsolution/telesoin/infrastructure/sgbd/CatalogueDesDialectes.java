package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Les dialectes que l'API connaît, un par SGBD (ADR-0213). Le SGBD servi est une donnée de configuration
 * ({@code telesoin.persistance.sgbd}); ce catalogue en rend le dialecte. Prendre en charge un SGBD de plus, c'est
 * ajouter son dialecte à la liste, sans toucher aux autres.
 */
public final class CatalogueDesDialectes {

    private final Map<Sgbd, DialecteSql> parSgbd;

    public CatalogueDesDialectes(List<DialecteSql> dialectes) {
        Map<Sgbd, DialecteSql> index = new EnumMap<>(Sgbd.class);
        for (DialecteSql dialecte : dialectes) {
            if (index.putIfAbsent(dialecte.sgbd(), dialecte) != null) {
                throw new IllegalArgumentException("Deux dialectes pour " + dialecte.sgbd().nomDuProduit() + ".");
            }
        }
        this.parSgbd = Collections.unmodifiableMap(index);
    }

    /** Les dialectes livrés avec l'API. */
    public static CatalogueDesDialectes livres() {
        return new CatalogueDesDialectes(List.of(new DialectePostgres(), new DialecteSqlServer(), new DialecteOracle()));
    }

    /**
     * Le dialecte du SGBD que nomme la configuration.
     *
     * @throws SgbdNonPrisEnCharge pour un nom inconnu, ou un SGBD sans dialecte
     */
    public DialecteSql pour(String nomDeConfiguration) {
        Sgbd sgbd = Sgbd.depuisLaConfiguration(nomDeConfiguration);
        DialecteSql dialecte = parSgbd.get(sgbd);
        if (dialecte == null) {
            throw new SgbdNonPrisEnCharge(nomDeConfiguration);
        }
        return dialecte;
    }
}
