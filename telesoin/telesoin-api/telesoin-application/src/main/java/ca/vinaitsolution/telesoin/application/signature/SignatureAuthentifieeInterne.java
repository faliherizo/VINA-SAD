package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauDUnAutreFournisseur;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import java.time.Clock;
import java.util.Optional;

/**
 * La signature authentifiée interne (ADR-0041), fournisseur par défaut (ADR-0093) : l'acte est attesté par Télésoin
 * lui-même — personne authentifiée, preuve d'identité fraîche, empreinte figée —, sans jeton cryptographique ni
 * horodatage d'une autorité tierce. Son sceau consigne l'empreinte et l'instant; le vérifier, c'est comparer
 * l'empreinte recalculée à celle qu'il a consignée. Rien n'est inventé au-delà : ni signataire certifié, ni niveau.
 */
public final class SignatureAuthentifieeInterne implements ServiceDeSignatureElectronique {

    public static final String FOURNISSEUR = "interne";

    private final Clock horloge;

    public SignatureAuthentifieeInterne(Clock horloge) {
        this.horloge = horloge;
    }

    @Override
    public String fournisseur() {
        return FOURNISSEUR;
    }

    @Override
    public boolean horodate() {
        return false;
    }

    @Override
    public SceauElectronique sceller(EmpreinteDuContenu empreinte) {
        return new SceauElectronique(FOURNISSEUR, empreinte, Optional.empty(), false, horloge.instant());
    }

    @Override
    public VerificationDuSceau verifier(EmpreinteDuContenu empreinte, SceauElectronique sceau) {
        if (!sceau.estDe(FOURNISSEUR)) {
            throw new SceauDUnAutreFournisseur(sceau, FOURNISSEUR);
        }
        return new VerificationDuSceau(sceau.empreinte().equals(empreinte), Optional.empty(), Optional.empty(),
                Optional.empty());
    }
}
