package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Map;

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
}
