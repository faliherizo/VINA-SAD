package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Le registre des fournisseurs de signature personnelle (ADR-0126) : un fournisseur de plus s'ajoute à la liste
 * déclarée à la composition; l'établissement en retient un par configuration, ou aucun.
 */
public final class SignaturesPersonnelles {

    private final Map<String, ServiceDeSignaturePersonnelle> parCode;
    private final ChoixDeLaSignaturePersonnelle choix;

    public SignaturesPersonnelles(List<ServiceDeSignaturePersonnelle> fournisseurs, ChoixDeLaSignaturePersonnelle choix) {
        this.parCode = fournisseurs.stream().collect(Collectors.toUnmodifiableMap(
                ServiceDeSignaturePersonnelle::fournisseur, Function.identity()));
        this.choix = choix;
    }

    /** Aucun fournisseur, aucun établissement : la signature personnelle n'est offerte nulle part. */
    public static SignaturesPersonnelles aucune() {
        return new SignaturesPersonnelles(List.of(), etablissement -> Optional.empty());
    }

    /** Ce qu'exige l'établissement, s'il exige la signature personnelle. */
    public Optional<ReglageDeSignaturePersonnelle> reglage(IdentifiantEtablissement etablissement) {
        return choix.pour(etablissement);
    }

    public ServiceDeSignaturePersonnelle de(String fournisseur) {
        return Optional.ofNullable(parCode.get(fournisseur)).orElseThrow(() -> new SignatureElectroniqueIndisponible(
                "Le fournisseur de signature personnelle « %s » n'est pas configuré.".formatted(fournisseur)));
    }
}
