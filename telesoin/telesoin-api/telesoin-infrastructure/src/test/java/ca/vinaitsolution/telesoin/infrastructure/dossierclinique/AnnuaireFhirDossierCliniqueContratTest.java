package ca.vinaitsolution.telesoin.infrastructure.dossierclinique;

import ca.vinaitsolution.telesoin.domain.usager.AnnuaireDossierClinique;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;

/** Le contrat de l'annuaire du dossier clinique joué contre l'annuaire FHIR, sur un serveur FHIR local (US-651). */
@DisplayName("Annuaire FHIR sur serveur FHIR local — contrat du port (ADR-0066, US-651)")
class AnnuaireFhirDossierCliniqueContratTest extends ContratDeLAnnuaireDuDossierClinique {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private final ServeurFhirLocal serveur = new ServeurFhirLocal(List.of(
            new ServeurFhirLocal.Patient("TREL48031212", "Tremblay", "Louise", "1948-03-12"),
            new ServeurFhirLocal.Patient("COTM60071513", "Côté", "Marguerite", "1960-07-15")));

    @AfterEach
    void arreter() {
        serveur.close();
    }

    @Override
    protected AnnuaireDossierClinique annuaire() {
        return new AnnuaireFhirDossierClinique(JSON, serveur.adresse());
    }

    @Override
    protected AnnuaireDossierClinique annuaireInjoignable() {
        return new AnnuaireFhirDossierClinique(JSON, "http://127.0.0.1:1");
    }
}
