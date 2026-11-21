package ca.vinaitsolution.telesoin.domain.charge;

/**
 * Référentiel du module des charges (critère 5.10 du Devis, ADR-0045) : le rôle d'un intervenant auprès
 * de l'usager qui lui est attribué. L'attribut « exclusif » est lu par le code : un rôle exclusif (l'intervenant
 * pivot) n'est tenu que par un intervenant à la fois pour un même usager.
 */
public final class ReferentielsDesCharges {

    public static final String ROLE = "role-aupres-de-l-usager";
    public static final String ATTRIBUT_EXCLUSIF = "exclusif";

    private ReferentielsDesCharges() {
    }
}
