package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;

/**
 * Port : ce que disent les consentements d'un usager d'un traitement qui relève d'une finalité
 * (critère 16.18 du Devis, ADR-0028).
 *
 * <p>Chaque traitement concerné le consulte <strong>au moment d'agir</strong>, à partir de ce qui est
 * consigné en base : une révocation produit son effet au traitement suivant, sans attendre
 * l'expiration d'un cache ni d'une session. L'établissement est passé explicitement, et non tiré d'un
 * contexte d'utilisateur, parce que plusieurs traitements s'exécutent sans personne derrière eux
 * (ordonnanceur des rappels, réception des trames).
 */
public interface ConsentementsParFinalite {

    VerdictDeConsentement verifier(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                   TraitementSoumisAuConsentement traitement);

    /** Lève {@link ConsentementManquant}, motif en clair, si le traitement n'est pas admis. */
    default void exiger(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                        TraitementSoumisAuConsentement traitement) {
        verifier(etablissement, usager, traitement).exiger();
    }

    default boolean admet(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                          TraitementSoumisAuConsentement traitement) {
        return verifier(etablissement, usager, traitement).estAdmis();
    }
}
