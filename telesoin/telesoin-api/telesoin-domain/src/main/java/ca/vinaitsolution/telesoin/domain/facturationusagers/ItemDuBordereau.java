package ca.vinaitsolution.telesoin.domain.facturationusagers;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Les items 5 à 12 du bordereau de prix (addenda no 3; US-630, ADR-0250) : droits d'utilisation, hébergement,
 * maintenance et soutien inclus, à un coût unitaire annuel par année du contrat.
 */
public enum ItemDuBordereau {

    /** Catégorie soins infirmiers (infirmière, infirmière auxiliaire). */
    ITEM_5(5, ModeleDeLicence.UTILISATEURS, null),
    /** Catégorie soins d'assistance (ASSS). */
    ITEM_6(6, ModeleDeLicence.UTILISATEURS, null),
    /** Catégorie social (TS, TTS, TES, ARH, autres). */
    ITEM_7(7, ModeleDeLicence.UTILISATEURS, null),
    /** Catégorie administrative. */
    ITEM_8(8, ModeleDeLicence.UTILISATEURS, null),
    /** Catégorie réadaptation. */
    ITEM_9(9, ModeleDeLicence.UTILISATEURS, null),
    /** Pilote et copilote de la solution. */
    ITEM_10(10, ModeleDeLicence.UTILISATEURS, null),
    /** Licence usager long terme. */
    ITEM_11(11, ModeleDeLicence.USAGERS, TypeDeSuivi.LONG_TERME),
    /** Licence usager court terme (une semaine à trois mois). */
    ITEM_12(12, ModeleDeLicence.USAGERS, TypeDeSuivi.COURT_TERME);

    private final int numero;
    private final ModeleDeLicence modele;
    private final TypeDeSuivi typeDeSuivi;

    ItemDuBordereau(int numero, ModeleDeLicence modele, TypeDeSuivi typeDeSuivi) {
        this.numero = numero;
        this.modele = modele;
        this.typeDeSuivi = typeDeSuivi;
    }

    public int numero() {
        return numero;
    }

    public ModeleDeLicence modele() {
        return modele;
    }

    /** Le type de suivi que l'item facture; vide pour une licence d'utilisateur. */
    public Optional<TypeDeSuivi> typeDeSuivi() {
        return Optional.ofNullable(typeDeSuivi);
    }

    /** Les items d'un modèle, dans l'ordre du bordereau. */
    public static List<ItemDuBordereau> du(ModeleDeLicence modele) {
        return Arrays.stream(values()).filter(item -> item.modele == modele).toList();
    }

    /** L'item qui facture ce type de suivi. */
    public static ItemDuBordereau pour(TypeDeSuivi type) {
        return type == TypeDeSuivi.COURT_TERME ? ITEM_12 : ITEM_11;
    }
}
