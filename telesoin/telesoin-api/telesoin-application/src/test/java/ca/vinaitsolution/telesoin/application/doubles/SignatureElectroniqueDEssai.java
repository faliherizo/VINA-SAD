package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauDUnAutreFournisseur;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

/**
 * Un fournisseur tiers de signature en mémoire (ADR-0093), fidèle au contrat du port : il rend une « signature » liée à
 * l'empreinte, horodatée, et ne la dit valide que sur cette empreinte; il peut être rendu indisponible.
 */
public final class SignatureElectroniqueDEssai implements ServiceDeSignatureElectronique {

    public static final String FOURNISSEUR = "tiers-essai";
    public static final String SIGNATAIRE = "CN=Cachet d'essai";

    private final Clock horloge;
    private boolean indisponible;

    public SignatureElectroniqueDEssai(Clock horloge) {
        this.horloge = horloge;
    }

    public void rendreIndisponible() {
        indisponible = true;
    }

    @Override
    public String fournisseur() {
        return FOURNISSEUR;
    }

    @Override
    public boolean horodate() {
        return true;
    }

    @Override
    public SceauElectronique sceller(EmpreinteDuContenu empreinte) {
        exigerDisponible();
        return new SceauElectronique(FOURNISSEUR, empreinte, Optional.of(signature(empreinte)), true, horloge.instant());
    }

    @Override
    public VerificationDuSceau verifier(EmpreinteDuContenu empreinte, SceauElectronique sceau) {
        if (!sceau.estDe(FOURNISSEUR)) {
            throw new SceauDUnAutreFournisseur(sceau, FOURNISSEUR);
        }
        exigerDisponible();
        Instant horodatage = sceau.scelleLe();
        return new VerificationDuSceau(sceau.signature().filter(signature(empreinte)::equals).isPresent(),
                Optional.of(SIGNATAIRE), Optional.of(horodatage), Optional.of("CAdES-B-T"));
    }

    private void exigerDisponible() {
        if (indisponible) {
            throw new SignatureElectroniqueIndisponible("Le fournisseur d'essai ne répond pas.");
        }
    }

    private static String signature(EmpreinteDuContenu empreinte) {
        return Base64.getEncoder().encodeToString(("essai:" + empreinte.hex()).getBytes(StandardCharsets.UTF_8));
    }
}
