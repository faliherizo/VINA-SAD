package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.identite.SourceDesPolitiquesDAuthentification;
import java.time.Instant;

/**
 * Ce que l'établissement d'un compte décide de sa connexion : sa politique, et l'éventuelle
 * autorisation d'accès local qui l'en dispense (devis 18.1, 18.3, 18.5).
 *
 * <p>Réunies parce que les deux portes — mot de passe et fédération — les consultent ensemble, et
 * qu'une porte qui en oublierait une moitié deviendrait le contournement de l'autre.
 */
public class ReglesDeConnexion {

    private final SourceDesPolitiquesDAuthentification politiques;
    private final DepotAccesLocaux accesLocaux;
    private final boolean secondFacteurImpose;
    private final SuspensionDuSecondFacteur suspension;
    private final ImpositionsDuSecondFacteur impositions;

    /**
     * @param secondFacteurImpose faux seulement en développement et en essai, où les comptes de
     *                            démonstration n'ont pas de second facteur; la production refuse de
     *                            démarrer ainsi
     */
    public ReglesDeConnexion(SourceDesPolitiquesDAuthentification politiques, DepotAccesLocaux accesLocaux,
                             boolean secondFacteurImpose) {
        this(politiques, accesLocaux, secondFacteurImpose, SuspensionDuSecondFacteur.AUCUNE);
    }

    /** Avec une suspension datée de l'obligation, décidée par l'exploitation. */
    public ReglesDeConnexion(SourceDesPolitiquesDAuthentification politiques, DepotAccesLocaux accesLocaux,
                             boolean secondFacteurImpose, SuspensionDuSecondFacteur suspension) {
        this(politiques, accesLocaux, secondFacteurImpose, suspension, ImpositionsDuSecondFacteur.AUCUNE);
    }

    /** Avec, en plus, le second facteur imposé à un compte à son ouverture par activation (US-643). */
    public ReglesDeConnexion(SourceDesPolitiquesDAuthentification politiques, DepotAccesLocaux accesLocaux,
                             boolean secondFacteurImpose, SuspensionDuSecondFacteur suspension,
                             ImpositionsDuSecondFacteur impositions) {
        this.politiques = politiques;
        this.accesLocaux = accesLocaux;
        this.secondFacteurImpose = secondFacteurImpose;
        this.suspension = suspension;
        this.impositions = impositions;
    }

    public PolitiqueDAuthentification politiqueDe(CompteUtilisateur compte) {
        return politiques.de(compte.etablissement());
    }

    /** Une autorisation échue ne dispense de rien : elle aurait dû être revue. */
    public boolean accesLocalEnVigueur(CompteUtilisateur compte, Instant maintenant) {
        return accesLocaux.de(compte.etablissement(), compte.identifiant())
                .map(acces -> acces.estEnVigueurA(maintenant))
                .orElse(false);
    }

    /**
     * Le second facteur est-il imposé à ce compte, en cet instant ? Une suspension en cours n'en dispense que
     * l'enrôlement : un facteur déjà actif continue de se vérifier à la connexion. Elle ne dispense jamais le
     * partenaire externe (addenda no 3, Q16; ADR-0234).
     *
     * <p>Le facteur imposé à un compte à son ouverture par activation (US-643) l'est toujours : c'est une décision
     * prise pour ce compte — l'établissement l'impose, ou l'usager a demandé l'accès sans code remis en personne —, non
     * l'obligation générale que lèvent les comptes de démonstration ou une suspension de l'exploitation.
     */
    public boolean imposeLeSecondFacteur(CompteUtilisateur compte, Instant maintenant) {
        if (impositions.imposeA(compte)) {
            return true;
        }
        if (!secondFacteurImpose) {
            return false;
        }
        if (PolitiqueDAuthentification.imposeSansDispense(compte.roles())) {
            return true;
        }
        return !suspension.estEnCoursA(maintenant)
                && PolitiqueDAuthentification.imposeLeSecondFacteur(compte.roles(), accesLocalEnVigueur(compte, maintenant));
    }
}
