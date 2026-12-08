package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Rattachement d'un usager à son territoire de résidence et à ses programmes (critères 1.3, 5.10 et
 * 12.1 du Devis).
 *
 * <p>Facultatif à tous égards : les usagers inscrits avant ce rattachement n'en ont pas, et leur en
 * prêter un — le territoire du premier CLSC venu, un programme « par défaut » — fausserait la charge
 * des territoires qu'il alimente. Un usager non rattaché reste un usager entier; il est seulement
 * compté à part.
 *
 * <p>Le territoire est d'abord un axe de répartition, non une barrière (AD-05) : il ne borne l'accès au
 * dossier que si l'établissement l'a réglé ainsi (QR-06, ADR-0197).
 *
 * @param territoire code du territoire de résidence, s'il est connu
 * @param programmes programmes dont l'usager relève (référentiel {@code programme})
 */
public record RattachementDeLUsager(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                    Optional<String> territoire, Set<IdentifiantValeur> programmes) {

    public RattachementDeLUsager {
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.usager.rattachement-nomme-son-usager-son-etablissement",
                    "Un rattachement nomme son usager et son établissement.");
        }
        territoire = territoire == null ? Optional.empty()
                : territoire.filter(code -> !code.isBlank()).map(code -> code.trim().toUpperCase());
        programmes = programmes == null ? Set.of() : Set.copyOf(programmes);
    }

    /** L'usager que rien ne rattache encore. */
    public static RattachementDeLUsager aucun(IdentifiantUsager usager, IdentifiantEtablissement etablissement) {
        return new RattachementDeLUsager(usager, etablissement, Optional.empty(), Set.of());
    }

    public RattachementDeLUsager rattache(Optional<String> nouveauTerritoire,
                                          Set<IdentifiantValeur> nouveauxProgrammes) {
        return new RattachementDeLUsager(usager, etablissement, nouveauTerritoire, nouveauxProgrammes);
    }

    /**
     * Le territoire que ce rattachement choisit de neuf, s'il en choisit un.
     *
     * <p>Seul un choix nouveau doit porter sur un territoire actif : garder celui qu'on a déjà, même
     * désactivé depuis, ne réécrit rien — et l'exiger forcerait à déplacer l'usager pour pouvoir
     * corriger ses programmes.
     */
    public Optional<String> territoireChoisiDepuis(RattachementDeLUsager precedent) {
        return territoire.filter(code -> !precedent.territoire().equals(territoire));
    }

    /** Les programmes que ce rattachement ajoute au précédent — même règle que le territoire. */
    public Set<IdentifiantValeur> programmesAjoutesDepuis(RattachementDeLUsager precedent) {
        Set<IdentifiantValeur> ajoutes = new HashSet<>(programmes);
        ajoutes.removeAll(precedent.programmes());
        return Set.copyOf(ajoutes);
    }
}
