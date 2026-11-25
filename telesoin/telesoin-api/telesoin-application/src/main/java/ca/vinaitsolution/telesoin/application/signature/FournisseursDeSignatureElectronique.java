package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Le registre des fournisseurs de signature électronique (ADR-0093) : un fournisseur de plus s'ajoute à la liste
 * déclarée à la composition, sans toucher aux cas d'utilisation. Le fournisseur qui scelle se lit dans la
 * configuration de l'établissement; celui qui vérifie est toujours celui qui a scellé, même si la configuration a
 * changé depuis.
 */
public final class FournisseursDeSignatureElectronique {

    private final Map<String, ServiceDeSignatureElectronique> parCode;
    private final ChoixDuFournisseurDeSignature choix;

    public FournisseursDeSignatureElectronique(List<ServiceDeSignatureElectronique> fournisseurs,
                                               ChoixDuFournisseurDeSignature choix) {
        this.parCode = fournisseurs.stream().collect(Collectors.toUnmodifiableMap(
                ServiceDeSignatureElectronique::fournisseur, Function.identity()));
        this.choix = choix;
    }

    /** Le fournisseur qui scelle les actes de cet établissement. */
    public ServiceDeSignatureElectronique pour(IdentifiantEtablissement etablissement) {
        return de(choix.fournisseurDe(etablissement));
    }

    /** Le fournisseur de ce code : celui qui a apposé un sceau, pour le vérifier. */
    public ServiceDeSignatureElectronique de(String fournisseur) {
        return Optional.ofNullable(parCode.get(fournisseur)).orElseThrow(() -> new SignatureElectroniqueIndisponible(
                "Le fournisseur de signature « %s » n'est pas configuré sur cette plateforme.".formatted(fournisseur)));
    }
}
