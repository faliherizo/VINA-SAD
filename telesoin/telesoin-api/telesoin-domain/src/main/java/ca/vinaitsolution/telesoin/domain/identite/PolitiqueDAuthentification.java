package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.util.EnumSet;
import java.util.Set;

/**
 * Règles d'authentification d'un établissement (devis 18.1, 18.3, 18.5, 18.9, 18.14).
 *
 * <p>Elles décident ce que le code fixait jusqu'ici ou ne décidait pas : qui peut encore se
 * connecter par mot de passe local, à qui le second facteur est imposé, et combien de temps une
 * session vit sans activité ou sans nouvelle preuve d'identité.
 *
 * @param connexionInstitutionnelleObligatoire le mot de passe local est refusé au personnel de
 *                                             l'établissement, sauf accès local autorisé
 * @param inactivite                           durée sans activité au-delà de laquelle la session se ferme
 * @param fenetreDeReauthentification          ancienneté maximale de la dernière preuve d'identité
 *                                             pour une action sensible
 * @param revalidationInstitutionnelle         durée de vie maximale d'une session ouverte par le
 *                                             fournisseur institutionnel avant revalidation chez lui
 */
public record PolitiqueDAuthentification(boolean connexionInstitutionnelleObligatoire,
                                         SeuilsDeVerrouillage verrouillage, Duration inactivite,
                                         Duration fenetreDeReauthentification,
                                         Duration revalidationInstitutionnelle) {

    /**
     * Rôles du personnel de l'établissement, celui que gère son service d'identités.
     *
     * <p>L'usager, le proche aidant et le personnel de milieu de vie ne figurent pas dans l'annuaire
     * de l'établissement : leur imposer la connexion institutionnelle leur fermerait la porte. Le
     * super-administrateur relève de l'exploitant de la plateforme, non de l'établissement.
     */
    private static final Set<Role> PERSONNEL_DE_L_ETABLISSEMENT = EnumSet.of(Role.ROLE_TS_INTERVENANT,
            Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_PARC, Role.ROLE_TS_EXTRACTION,
            Role.ROLE_TS_ADMINISTRATION);

    /** Comptes à privilèges : le second facteur leur est imposé (devis 18.5, 18.9). */
    private static final Set<Role> PRIVILEGIES = EnumSet.of(Role.ROLE_TS_ADMINISTRATION, Role.ROLE_TS_SUPER_ADMIN);

    /**
     * Comptes gérés dans la solution pour des organisations externes, hors du service d'identités de l'établissement :
     * l'authentification multifacteur leur est obligatoire, sans dispense (addenda no 3, Q16; ADR-0234).
     */
    private static final Set<Role> PARTENAIRES_EXTERNES = EnumSet.of(Role.ROLE_TS_PARTENAIRE);

    public static final PolitiqueDAuthentification PAR_DEFAUT = new PolitiqueDAuthentification(false,
            SeuilsDeVerrouillage.PAR_DEFAUT, Duration.ofMinutes(30), Duration.ofMinutes(15), Duration.ofMinutes(240));

    public PolitiqueDAuthentification {
        if (verrouillage == null) {
            throw new RegleMetierViolee("refus.domaine.identite.politique-authentification-fixe-ses-seuils",
                    "Une politique d'authentification fixe ses seuils de verrouillage.");
        }
        exigerPositive(inactivite, "délai d'inactivité");
        exigerPositive(fenetreDeReauthentification, "fenêtre de réauthentification");
        exigerPositive(revalidationInstitutionnelle, "durée de revalidation institutionnelle");
    }

    private static void exigerPositive(Duration duree, String nom) {
        if (duree == null || duree.isNegative() || duree.isZero()) {
            throw new RegleMetierViolee("refus.domaine.identite.doit-etre-duree-positive",
                    "La {{nom}} doit être une durée positive.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
    }

    /**
     * Ce compte doit-il passer par le fournisseur institutionnel ?
     *
     * @param accesLocalEnVigueur une autorisation d'accès local, inventoriée et non échue, l'en dispense
     */
    public boolean refuseLeMotDePasseLocal(Set<Role> roles, boolean accesLocalEnVigueur) {
        return connexionInstitutionnelleObligatoire && !accesLocalEnVigueur
                && roles.stream().anyMatch(PERSONNEL_DE_L_ETABLISSEMENT::contains);
    }

    /**
     * Le second facteur est-il imposé à ce compte ?
     *
     * <p>À tout compte privilégié, à tout compte autorisé à contourner la connexion
     * institutionnelle — c'est précisément le compte que l'annuaire ne protège pas —, et à tout compte de
     * partenaire externe, que l'annuaire ne connaît pas du tout.
     */
    public static boolean imposeLeSecondFacteur(Set<Role> roles, boolean accesLocalEnVigueur) {
        return accesLocalEnVigueur || roles.stream().anyMatch(PRIVILEGIES::contains) || imposeSansDispense(roles);
    }

    /**
     * Le second facteur est-il imposé à ce compte sans qu'aucune suspension de l'exploitation puisse l'en dispenser ?
     * C'est le cas du partenaire externe (Q16) : son portail exige de toute façon un facteur actif, une session
     * ouverte sans lui ne servirait à rien d'autre qu'à l'enrôler.
     */
    public static boolean imposeSansDispense(Set<Role> roles) {
        return roles.stream().anyMatch(PARTENAIRES_EXTERNES::contains);
    }
}
