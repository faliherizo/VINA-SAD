package ca.vinaitsolution.telesoin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.TraiterLesRepresentations;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Un passage par établissement servi; le choix de ces établissements est éprouvé par {@link EtablissementsServisTest}. */
@DisplayName("Ordonnanceur des représentations (US-646)")
class OrdonnanceurDesRepresentationsTest {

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
        TraiterLesRepresentations traiter = mock(TraiterLesRepresentations.class);
        when(traiter.traiter(occupe)).thenReturn(new TraiterLesRepresentations.Bilan(1, 1, 1));
        when(traiter.traiter(calme)).thenReturn(new TraiterLesRepresentations.Bilan(0, 0, 0));

        new OrdonnanceurDesRepresentations(etablissements, traiter).traiterLesRepresentations();

        verify(traiter).traiter(occupe);
        verify(traiter).traiter(calme);
        verifyNoMoreInteractions(traiter);
    }
}
