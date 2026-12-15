package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.DocumentAHorodater;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.ExigenceDHorodatage;
import ca.vinaitsolution.telesoin.domain.signature.HorodatageNonOffert;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Le registre des fournisseurs de signature électronique (ADR-0093) : un fournisseur de plus s'ajoute à la liste
 * déclarée à la composition, sans toucher aux cas d'utilisation. Le fournisseur qui scelle se lit dans la
 * configuration de l'établissement; celui qui vérifie est toujours celui qui a scellé, même si la configuration a
 * changé depuis.
 *
 * <p>US-653 (ADR-0273) : le document décide en plus s'il lui faut un horodatage. Quand il en faut un et que le
 * fournisseur retenu n'horodate pas, c'est l'autorité d'horodatage de la plateforme, s'il y en a une, qui scelle.
 */
public final class FournisseursDeSignatureElectronique {

    private final Map<String, ServiceDeSignatureElectronique> parCode;
    private final ChoixDuFournisseurDeSignature choix;
    private final AutoriteDHorodatage horodatage;

    /**
     * Ce qui décide de l'horodatage : l'exigence par document, et l'autorité qui horodate les sceaux d'un fournisseur
     * qui ne le fait pas lui-même — vide si la plateforme n'en a pas.
     */
    public record AutoriteDHorodatage(ExigencesDHorodatage exigences,
                                      Optional<ServiceDeSignatureElectronique> service) {

        public AutoriteDHorodatage {
            Objects.requireNonNull(exigences, "exigences");
            Objects.requireNonNull(service, "service");
        }

        /** Aucune autorité : les exigences recommandées, que seul le fournisseur retenu peut satisfaire. */
        public static AutoriteDHorodatage aucune() {
            return new AutoriteDHorodatage(ExigencesDHorodatage.recommandees(), Optional.empty());
        }
    }

    public FournisseursDeSignatureElectronique(List<ServiceDeSignatureElectronique> fournisseurs,
                                               ChoixDuFournisseurDeSignature choix) {
        this(fournisseurs, choix, AutoriteDHorodatage.aucune());
    }

    public FournisseursDeSignatureElectronique(List<ServiceDeSignatureElectronique> fournisseurs,
                                               ChoixDuFournisseurDeSignature choix, AutoriteDHorodatage horodatage) {
        this.parCode = Stream.concat(fournisseurs.stream(), horodatage.service().stream()).collect(
                Collectors.toUnmodifiableMap(ServiceDeSignatureElectronique::fournisseur, Function.identity()));
        this.choix = choix;
        this.horodatage = horodatage;
    }

    /** Scelle ce document par le fournisseur de l'établissement, avec l'horodatage que l'établissement en exige. */
    public SceauElectronique sceller(IdentifiantEtablissement etablissement, DocumentAHorodater document,
                                     EmpreinteDuContenu empreinte) {
        ServiceDeSignatureElectronique retenu = pour(etablissement);
        ExigenceDHorodatage exigence = horodatage.exigences().exigence(etablissement, document);
        if (!exigence.estRecherche() || retenu.horodate()) {
            return exigerLHorodatage(exigence, retenu.sceller(empreinte));
        }
        if (horodatage.service().isEmpty()) {
            if (exigence.estObligatoire()) {
                throw new HorodatageNonOffert(document);
            }
            return retenu.sceller(empreinte);
        }
        return horodater(exigence, retenu, empreinte);
    }

    /** Facultatif, l'horodatage ne retient pas la signature d'un document clinique quand l'autorité ne répond pas. */
    private SceauElectronique horodater(ExigenceDHorodatage exigence, ServiceDeSignatureElectronique retenu,
                                        EmpreinteDuContenu empreinte) {
        try {
            return horodatage.service().orElseThrow().sceller(empreinte);
        } catch (SignatureElectroniqueIndisponible panne) {
            if (exigence.estObligatoire()) {
                throw panne;
            }
            return retenu.sceller(empreinte);
        }
    }

    private static SceauElectronique exigerLHorodatage(ExigenceDHorodatage exigence, SceauElectronique sceau) {
        if (exigence.estObligatoire() && !sceau.horodate()) {
            throw new SignatureElectroniqueIndisponible("Le fournisseur de signature n'a pas horodaté ce document, et "
                    + "votre établissement l'exige; réessayez dans un moment.");
        }
        return sceau;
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
