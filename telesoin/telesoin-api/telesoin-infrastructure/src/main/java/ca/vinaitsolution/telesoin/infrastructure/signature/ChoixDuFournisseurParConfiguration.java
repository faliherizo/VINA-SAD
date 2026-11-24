package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.application.signature.ChoixDuFournisseurDeSignature;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Map;

/**
 * Le fournisseur de signature tiré de la configuration de l'environnement (ADR-0093) : un fournisseur par défaut, et,
 * par code d'établissement, celui qui le remplace ({@code telesoin.signature-electronique.*}).
 */
public final class ChoixDuFournisseurParConfiguration implements ChoixDuFournisseurDeSignature {

    private final String parDefaut;
    private final Map<String, String> parEtablissement;

    public ChoixDuFournisseurParConfiguration(String parDefaut, Map<String, String> parEtablissement) {
        if (parDefaut == null || parDefaut.isBlank()) {
            throw new IllegalArgumentException("Nommez le fournisseur de signature par défaut.");
        }
        this.parDefaut = parDefaut;
        this.parEtablissement = Map.copyOf(parEtablissement);
    }

    @Override
    public String fournisseurDe(IdentifiantEtablissement etablissement) {
        return parEtablissement.getOrDefault(etablissement.code(), parDefaut);
    }
}
