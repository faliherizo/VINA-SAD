package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.CatalogueDesLibellesParRessources;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Le libellé d'une valeur codée que le serveur expose — protocole, format, type de question —, dans la langue de
 * la requête (critère 1.2, ADR-0123).
 *
 * <p>Le domaine garde son libellé français; la frontière web le traduit par la clé
 * {@code valeur.<énumération>.<constante>} du fichier {@code i18n/valeurs_<langue>.properties}, et rend le français
 * quand la langue demandée n'est pas livrée ou ne traduit pas la valeur. Le fichier français reprend, mot pour mot,
 * le libellé du domaine ({@code LibellesDesValeursTest}).
 */
@Component
public class LibellesDesValeurs {

    private final CatalogueDesLibelles valeurs;

    public LibellesDesValeurs() {
        this(CatalogueDesLibellesParRessources.desValeurs().charger());
    }

    LibellesDesValeurs(CatalogueDesLibelles valeurs) {
        this.valeurs = valeurs;
    }

    /**
     * @param valeur   la constante exposée
     * @param francais son libellé du domaine, servi à défaut de traduction
     */
    public String libelle(Enum<?> valeur, String francais) {
        LangueDeLibelle langue = langueDemandee();
        if (LangueDeLibelle.FRANCAIS.equals(langue)) {
            return francais;
        }
        return valeurs.traduction(cle(valeur), langue).orElse(francais);
    }

    /** {@code valeur.protocole-transport.ble-gatt} pour {@code ProtocoleTransport.BLE_GATT}. */
    static CleDeLibelle cle(Enum<?> valeur) {
        String enumeration = valeur.getDeclaringClass().getSimpleName()
                .replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(Locale.ROOT);
        return new CleDeLibelle("valeur." + enumeration + "."
                + valeur.name().toLowerCase(Locale.ROOT).replace('_', '-'));
    }

    private static LangueDeLibelle langueDemandee() {
        String etiquette = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes requete
                ? requete.getRequest().getHeader("Accept-Language") : null;
        return LangueDeLibelle.depuisEtiquette(etiquette);
    }
}
