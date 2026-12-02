package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.PhraseRedigee;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.CatalogueDesLibellesParRessources;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Le libellé d'une valeur codée que le serveur expose — protocole, format, type de question —, dans la langue de
 * la requête (critère 1.2, ADR-0123), et les phrases que le serveur compose de données (extension du 2026-12-01).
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

    /**
     * Une phrase composée de données, dans la langue de la requête : le gabarit traduit de sa clé, rempli des mêmes
     * données; le français du code quand la langue est le français ou que la clé n'est pas traduite.
     */
    public String phrase(PhraseRedigee phrase) {
        LangueDeLibelle langue = langueDemandee();
        if (LangueDeLibelle.FRANCAIS.equals(langue)) {
            return phrase.enFrancais();
        }
        return valeurs.traduction(phrase.cle(), langue).map(phrase::selon).orElseGet(phrase::enFrancais);
    }

    /**
     * {@code valeur.protocole-transport.ble-gatt} pour {@code ProtocoleTransport.BLE_GATT}. Une énumération imbriquée
     * est préfixée du nom de sa classe englobante ({@code valeur.doublon-d-usagers-etat.*}) : plusieurs classes du
     * domaine déclarent une {@code Nature}, un {@code Etat} ou une {@code Origine}, de constantes et de libellés
     * différents, que le nom simple confondrait.
     */
    static CleDeLibelle cle(Enum<?> valeur) {
        Class<?> declarante = valeur.getDeclaringClass();
        String nom = declarante.getEnclosingClass() == null ? declarante.getSimpleName()
                : declarante.getEnclosingClass().getSimpleName() + declarante.getSimpleName();
        String enumeration = nom.replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(Locale.ROOT);
        return new CleDeLibelle("valeur." + enumeration + "."
                + valeur.name().toLowerCase(Locale.ROOT).replace('_', '-'));
    }

    private static LangueDeLibelle langueDemandee() {
        String etiquette = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes requete
                ? requete.getRequest().getHeader("Accept-Language") : null;
        return LangueDeLibelle.depuisEtiquette(etiquette);
    }
}
