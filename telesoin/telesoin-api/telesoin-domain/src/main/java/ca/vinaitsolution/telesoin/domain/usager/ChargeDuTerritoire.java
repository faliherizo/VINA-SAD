package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;

/**
 * Charge de cas d'un territoire : ses usagers rattachés, rapportés à la capacité de ses unités
 * (fondation des critères 5.9 et 5.10 du Devis).
 *
 * <p>La capacité d'une unité est le nombre d'intervenants qui y ont leur port d'attache, multiplié par
 * la charge de cas cible par intervenant — un paramètre surchargeable par territoire et par unité
 * (critère 1.3, ADR-0024) : un CLSC de la Haute-Gaspésie, aux distances plus longues, ne suit pas
 * autant d'usagers par intervenant qu'un CLSC urbain. Une cible nulle signifie « aucune cible
 * fixée » : l'unité ne compte alors pas dans la capacité, et la charge le dit plutôt que de prétendre
 * à une capacité qu'on ne connaît pas.
 */
public record ChargeDuTerritoire(String codeTerritoire, long usagers, List<Unite> unites) {

    /** Une unité du territoire, ses intervenants et la cible qui y vaut. */
    public record Unite(String code, long intervenants, long cibleParIntervenant) {

        public Unite {
            if (intervenants < 0 || cibleParIntervenant < 0) {
                throw new RegleMetierViolee("refus.domaine.usager.unite-compte-ni-intervenants-ni-cible-negatifs",
                        "Une unité ne compte ni intervenants ni cible négatifs.");
            }
        }

        public boolean aUneCible() {
            return cibleParIntervenant > 0;
        }

        public long capacite() {
            return intervenants * cibleParIntervenant;
        }
    }

    public ChargeDuTerritoire {
        if (usagers < 0) {
            throw new RegleMetierViolee("refus.domaine.usager.territoire-compte-usagers-negatifs",
                    "Un territoire ne compte pas d'usagers négatifs.");
        }
        unites = unites == null ? List.of() : List.copyOf(unites);
    }

    public long intervenants() {
        return unites.stream().mapToLong(Unite::intervenants).sum();
    }

    /** Somme des capacités des unités qui ont une cible. */
    public long capacite() {
        return unites.stream().filter(Unite::aUneCible).mapToLong(Unite::capacite).sum();
    }

    /**
     * Vrai si des intervenants travaillent dans une unité sans cible : la capacité affichée est alors
     * un plancher, non la capacité réelle du territoire.
     */
    public boolean capacitePartielle() {
        return unites.stream().anyMatch(unite -> unite.intervenants() > 0 && !unite.aUneCible());
    }

    /** Usagers au-delà de la capacité, zéro si elle suffit ou si aucune cible n'est fixée. */
    public long depassement() {
        long capacite = capacite();
        return capacite > 0 ? Math.max(0, usagers - capacite) : 0;
    }
}
