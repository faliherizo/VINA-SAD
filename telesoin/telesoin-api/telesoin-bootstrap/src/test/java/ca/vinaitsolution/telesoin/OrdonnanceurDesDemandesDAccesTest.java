package ca.vinaitsolution.telesoin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.TraiterLesDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Un passage par établissement servi; le choix de ces établissements est éprouvé par {@link EtablissementsServisTest}. */
@DisplayName("Ordonnanceur des demandes d'accès au portail (US-650)")
class OrdonnanceurDesDemandesDAccesTest {

    @Test
    @DisplayName("chaque établissement qui offre le module « usager » est traité, qu'il y ait à faire ou non")
    void delegation() {
        IdentifiantEtablissement occupe = new IdentifiantEtablissement("CISSS-A");
        IdentifiantEtablissement calme = new IdentifiantEtablissement("CISSS-B");
        Instant maintenant = Instant.parse("2026-12-12T15:00:00Z");
        EtablissementsServis etablissements = mock(EtablissementsServis.class);
        when(etablissements.offrant(EtablissementsServis.USAGER)).thenReturn(List.of(
                Etablissement.inscrire(occupe, "A", "essai", maintenant),
                Etablissement.inscrire(calme, "B", "essai", maintenant)));
        TraiterLesDemandesDAcces traiter = mock(TraiterLesDemandesDAcces.class);
        when(traiter.traiter(occupe)).thenReturn(new TraiterLesDemandesDAcces.Bilan(1, 2, 1));
        when(traiter.traiter(calme)).thenReturn(new TraiterLesDemandesDAcces.Bilan(0, 0, 0));

        new OrdonnanceurDesDemandesDAcces(etablissements, traiter).traiterLesDemandes();

        verify(traiter).traiter(occupe);
        verify(traiter).traiter(calme);
        verifyNoMoreInteractions(traiter);
    }
}
