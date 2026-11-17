package ca.vinaitsolution.telesoin.application.referentiel;

import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.Map;

/**
 * Une valeur telle qu'une liste ou l'administration la montre.
 *
 * @param libelle libellé dans la langue demandée, le français à défaut (ADR-0017)
 */
public record VueValeur(String id, String code, String libelle, String libelleFrancais,
                        String libelleAnglais, int ordre, boolean active, String parent,
                        Map<String, String> attributs, String codeExterne) {

    static VueValeur depuis(ValeurDeReferentiel valeur, String langue) {
        return new VueValeur(valeur.id().valeur().toString(), valeur.code(), valeur.libelles().dans(langue),
                valeur.libelles().francais(), valeur.libelles().anglais(), valeur.ordre(), valeur.active(),
                valeur.parentEventuel().map(parent -> parent.valeur().toString()).orElse(null),
                valeur.attributs(), valeur.codeExterne());
    }
}
