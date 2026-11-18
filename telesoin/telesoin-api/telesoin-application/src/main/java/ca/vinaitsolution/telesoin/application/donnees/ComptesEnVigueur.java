package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port de lecture : une session peut-elle encore agir sous ce compte ? (FONC-S06, FONC-S07, DYN-SA-02)
 *
 * <p>Une session HTTP garde, côté serveur, l'identité déposée à son ouverture; rien ne l'oblige à
 * savoir que le compte a disparu, qu'il a été désactivé, ou que son établissement a cessé d'ouvrir des
 * sessions depuis. Ce port est la question que chaque requête d'une session — et chaque trame et
 * chaque diffusion de la voie temps réel — pose avant d'être servie.
 *
 * <p>La réponse reprend <strong>les conditions de l'ouverture d'une session</strong>
 * ({@code OuvrirUneSession}) : le compte existe, il est actif, et son établissement est actif. Ce qui
 * refuse une connexion doit refuser aussi la session déjà ouverte : sinon désactiver un compte, ou
 * engager la clôture d'un établissement, n'arrêterait que ceux qui n'étaient pas connectés. Seul le
 * verrouillage temporaire après des échecs n'est pas repris : il vise qui devine un mot de passe, et
 * couper la session légitime de la titulaire sur les essais d'un tiers offrirait à n'importe qui un
 * moyen de la déconnecter.
 *
 * <p>Sans contexte d'autorisation, comme {@code DepotComptes#parIdentifiantDeConnexion} : il précède
 * précisément l'établissement du contexte de la requête. Il ne rend qu'un oui ou un non, rien du
 * compte.
 */
public interface ComptesEnVigueur {

    /**
     * Une session agit-elle encore légitimement sous cette identité dans cet établissement ?
     *
     * @param identite identité métier portée par la session (l'UUID du dossier, pour un usager)
     */
    boolean enVigueur(String identite, IdentifiantEtablissement etablissement);
}
