package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.plateforme.GererLesParametres;
import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique;
import ca.vinaitsolution.telesoin.application.signature.VoiesDeSignatureRetenues;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat de la signature au choix sur PostgreSQL réel (US-636, ADR-0242). */
@DisplayName("Signature au choix sur PostgreSQL : contrat commun aux SGBD")
class SignatureAuChoixSurPostgresTest extends ContratJpaSurPostgres implements ContratDeLaSignatureAuChoix {

    @Autowired private GererLesParametres gerer;
    @Autowired private FournisseursDeSignatureElectronique fournisseurs;
    @Autowired private VoiesDeSignatureRetenues voies;

    @Override
    public GererLesParametres gererLesParametres() {
        return gerer;
    }

    @Override
    public FournisseursDeSignatureElectronique fournisseursDeSignature() {
        return fournisseurs;
    }

    @Override
    public VoiesDeSignatureRetenues voiesDeSignature() {
        return voies;
    }
}
