package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Les totaux d'un relevé mensuel (US-630, ADR-0250) : tout ce que l'exploitation de la plateforme en voit. Aucun
 * usager n'y figure, ni nommé ni pseudonymisé — c'est le type que l'exploitation reçoit, et il n'a pas de ligne.
 *
 * @param montantTotal somme des deux types, ou {@code null} si le relevé ne porte pas de montant
 */
public record TotauxDuReleve(IdentifiantEtablissement etablissement, MoisDeFacturation mois, ModeleDeLicence modele,
                             int anneeDuContrat, int versionDeLaGrille, EffectifsDuMois effectifs,
                             FacturationDuType courtTerme, FacturationDuType longTerme, Montant montantTotal) {

    /** Vrai si le relevé porte un montant : modèle par usager, et les deux coûts de l'année sont à la grille. */
    public boolean estFacturable() {
        return montantTotal != null;
    }

    public FacturationDuType du(TypeDeSuivi type) {
        return type == TypeDeSuivi.COURT_TERME ? courtTerme : longTerme;
    }
}
