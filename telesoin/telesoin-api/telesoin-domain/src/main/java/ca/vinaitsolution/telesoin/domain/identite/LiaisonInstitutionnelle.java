package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Le lien, établi à la première connexion institutionnelle, entre le sujet immuable que le fournisseur atteste et le
 * compte Télésoin de son établissement (ADR-0158, qui complète ADR-0025).
 *
 * <p>La première fois, le compte est retrouvé par la revendication de rattachement (l'UPN, par exemple), parce que
 * c'est la seule valeur que l'administration de l'établissement connaît en ouvrant le compte. Ensuite, c'est le sujet
 * qui fait foi : un UPN renommé suit la même personne, et un UPN réattribué à une autre personne ne lui ouvre pas le
 * compte de la première — son sujet n'est pas celui du lien.
 *
 * @param compte identifiant de connexion du compte lié
 * @param lieeA  instant de la première connexion institutionnelle qui a établi le lien
 * @param locataire {@code tid} attesté à la liaison, ou {@code null} : conservé pour rapprocher, jamais pour identifier
 * @param objet     {@code oid} attesté à la liaison, ou {@code null} : idem (ADR-0249)
 */
public record LiaisonInstitutionnelle(IdentifiantEtablissement etablissement, SujetInstitutionnel sujet, String compte,
                                      Instant lieeA, String locataire, String objet) {

    /** Sans attribut de locataire. */
    public LiaisonInstitutionnelle(IdentifiantEtablissement etablissement, SujetInstitutionnel sujet, String compte,
                                   Instant lieeA) {
        this(etablissement, sujet, compte, lieeA, null, null);
    }

    public LiaisonInstitutionnelle {
        if (etablissement == null || sujet == null || compte == null || compte.isBlank() || lieeA == null) {
            throw new RegleMetierViolee("refus.domaine.identite.liaison-institutionnelle-complete",
                    "Une liaison institutionnelle nomme son établissement, le sujet attesté, le compte lié et son "
                    + "instant.");
        }
    }

    /** Ce lien désigne-t-il ce sujet? Faux pour le même compte attesté sous un autre sujet : une réattribution. */
    public boolean designe(SujetInstitutionnel attestee) {
        return sujet.equals(attestee);
    }
}
