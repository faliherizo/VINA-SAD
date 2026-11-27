package ca.vinaitsolution.telesoin.domain.plan;

/**
 * Ce qu'une section d'un gabarit de plan porte (critère 4.2 du Devis, ADR-0142).
 *
 * <p>Deux formes suffisent aux plans normés connus : la grille des éléments — problématique ou besoin, objectif,
 * moyens, responsables, échéance, résultats —, que le PII et le PSI nomment à leur façon; et le registre, liste
 * numérotée d'inscriptions datées et paraphées qui se closent sans s'effacer, comme les constats d'évaluation et les
 * directives infirmières du PTI.
 */
public enum NatureDeSection {
    /** La grille des éléments du plan; un gabarit en a au plus une. */
    ELEMENTS,
    /** Un registre d'inscriptions numérotées, datées, paraphées, closes au besoin. */
    REGISTRE
}
