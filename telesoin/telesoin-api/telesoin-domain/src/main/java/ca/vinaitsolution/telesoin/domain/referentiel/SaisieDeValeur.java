package ca.vinaitsolution.telesoin.domain.referentiel;

import java.util.Map;

/**
 * Ce que l'administration saisit pour une valeur (DYN-TA-01).
 *
 * @param parent valeur du type parent dont celle-ci relève; obligatoire pour une liste dépendante
 */
public record SaisieDeValeur(String code, Libelles libelles, Map<String, String> attributs,
                             IdentifiantValeur parent, String codeExterne) {

    public SaisieDeValeur {
        attributs = attributs == null ? Map.of() : Map.copyOf(attributs);
    }
}
