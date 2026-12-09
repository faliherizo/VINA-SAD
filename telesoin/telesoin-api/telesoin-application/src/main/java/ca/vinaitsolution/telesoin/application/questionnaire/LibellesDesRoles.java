package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Port de lecture : le libellé que l'établissement donne à chacun de ses rôles, par code.
 *
 * <p>Une règle d'applicabilité nomme les rôles par leur code (« ROLE_TS_INTERVENANT »), qui est ce que le
 * serveur compare; la personne qui la fixe lit le libellé (« Intervenant »). Un rôle sans libellé connu
 * est absent : l'écran montre alors son code plutôt que rien.
 */
@FunctionalInterface
public interface LibellesDesRoles {

    Map<String, String> libelles(IdentifiantEtablissement etablissement);

    /**
     * Les libellés des rôles de départ de l'établissement, par le rôle codé qu'ils reprennent.
     *
     * <p>Une règle nomme le rôle codé (« ROLE_TS_INTERVENANT »), alors que le rôle de l'établissement porte un code
     * court (« INTERVENANT ») : c'est donc {@code roleDeDepart} qui fait la clé, jamais {@code code}. Un rôle
     * personnalisé ne reprend aucun rôle codé, et aucune règle ne peut le nommer : il n'a pas de clé.
     */
    static LibellesDesRoles desRolesDeDepart(Function<IdentifiantEtablissement, RolesDEtablissement> roles) {
        return etablissement -> roles.apply(etablissement).roles().stream()
                .filter(role -> role.roleDeDepart() != null)
                .collect(Collectors.toMap(role -> role.roleDeDepart().name(), RoleDEtablissement::libelle,
                        (premier, second) -> premier));
    }
}
