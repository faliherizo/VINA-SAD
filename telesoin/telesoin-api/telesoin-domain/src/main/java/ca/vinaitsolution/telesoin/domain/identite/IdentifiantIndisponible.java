package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * US-648 (E10, ADR-0244) — l'identifiant de connexion demandé ne peut pas être attribué.
 *
 * <p>L'identifiant est unique sur toute la plateforme (§ 1.2 de l'étude du compte de l'usager) : il peut être pris dans
 * un autre établissement, que l'administration ne voit pas. Le refus est donc <strong>neutre</strong> — le même, que
 * le doublon soit dans son établissement ou dans un autre — et ne cite pas la valeur saisie : « déjà pris » dirait à
 * l'établissement B qu'un compte porte cet identifiant ailleurs, ce qu'il n'a pas à savoir.
 */
public class IdentifiantIndisponible extends RegleMetierViolee {

    public IdentifiantIndisponible() {
        super("refus.domaine.identite.identifiant-indisponible",
                "Identifiant indisponible : choisissez-en un autre.");
    }
}
