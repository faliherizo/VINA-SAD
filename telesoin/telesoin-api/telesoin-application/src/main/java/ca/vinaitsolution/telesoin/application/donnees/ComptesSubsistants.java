package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port de lecture de la destruction : un compte visé subsiste-t-il ? (FONC-S06, FONC-S07)
 *
 * <p>Distinct de {@link ComptesEnVigueur}, à dessein. La destruction doit constater que les comptes
 * effacés <em>n'existent plus</em>, non qu'ils ne peuvent plus agir : au terme du contrat,
 * l'établissement est déjà en clôture et aucun de ses comptes n'est plus en vigueur — poser la
 * question des sessions conclurait à tort que tout est effacé. La question des sessions est plus
 * stricte que celle-ci (un compte en vigueur existe d'abord) : quand plus rien ne subsiste, aucune
 * session ne peut agir, et l'attestation « sessions refusées » reste vraie.
 */
public interface ComptesSubsistants {

    /**
     * Ce compte existe-t-il encore, actif ou non, dans cet établissement ?
     *
     * @param identite identité métier (l'UUID du dossier, pour un usager)
     */
    boolean subsiste(String identite, IdentifiantEtablissement etablissement);

    /** Reste-t-il au moins un compte, actif ou non, dans cet établissement ? */
    boolean auMoinsUnDans(IdentifiantEtablissement etablissement);
}
