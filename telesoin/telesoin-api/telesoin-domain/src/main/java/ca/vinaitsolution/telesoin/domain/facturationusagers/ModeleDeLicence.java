package ca.vinaitsolution.telesoin.domain.facturationusagers;

/**
 * Le modèle de licence retenu au bordereau (addenda no 3; US-630, ADR-0250) : l'un <strong>ou</strong> l'autre,
 * jamais les deux.
 */
public enum ModeleDeLicence {

    /** Licences par catégorie d'utilisateurs : items 5 à 10. */
    UTILISATEURS,

    /** Licences par usager, en long terme (item 11) et en court terme (item 12). */
    USAGERS;

    /** Vrai si le relevé mensuel des usagers porte un montant : seul le modèle par usager se facture au mois. */
    public boolean seFactureAuxUsagers() {
        return this == USAGERS;
    }
}
