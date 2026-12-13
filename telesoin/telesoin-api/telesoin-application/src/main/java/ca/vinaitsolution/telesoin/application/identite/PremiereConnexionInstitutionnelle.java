package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;

/**
 * Ce qui suit la première connexion institutionnelle d'un compte, une fois son sujet lié (ADR-0249).
 *
 * <p>Appelé une seule fois par compte et par émetteur : c'est ce qui garantit que les groupes du jeton ne recalculent
 * jamais les rôles aux connexions suivantes.
 */
@FunctionalInterface
public interface PremiereConnexionInstitutionnelle {

    /** Rien ne suit : l'établissement ne lit pas les groupes. */
    PremiereConnexionInstitutionnelle SANS_SUITE = (etablissement, compte, groupes, instant) -> { };

    void constater(IdentifiantEtablissement etablissement, String compte, List<String> groupes, Instant instant);
}
