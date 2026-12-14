package ca.vinaitsolution.telesoin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.TraiterLesRepresentations;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Ordonnanceur de la représentations : un passage par établissement en service, rien pour les autres. */
@DisplayName("Ordonnanceur des représentations (US-646)")
class OrdonnanceurDesRepresentationsTest {

    @Test
    @DisplayName("chaque établissement en service est traité, qu'il ait des représentations touchées ou non; celui en préparation, non")
    void delegation() {
        IdentifiantEtablissement actif = new IdentifiantEtablissement("CISSS-A");
        IdentifiantEtablissement calme = new IdentifiantEtablissement("CISSS-B");
        IdentifiantEtablissement prepare = new IdentifiantEtablissement("CISSS-C");
        Instant maintenant = Instant.parse("2026-12-12T15:00:00Z");
        DepotEtablissements etablissements = mock(DepotEtablissements.class);
        when(etablissements.tous()).thenReturn(List.of(
                Etablissement.inscrire(actif, "A", "essai", maintenant),
                Etablissement.inscrire(calme, "B", "essai", maintenant),
                Etablissement.preparer(prepare, "C", "essai", maintenant)));
        TraiterLesRepresentations traiter = mock(TraiterLesRepresentations.class);
        when(traiter.traiter(actif)).thenReturn(new TraiterLesRepresentations.Bilan(1, 1, 1));
        when(traiter.traiter(calme)).thenReturn(new TraiterLesRepresentations.Bilan(0, 0, 0));

        new OrdonnanceurDesRepresentations(etablissements, traiter).traiterLesRepresentations();

        verify(traiter).traiter(actif);
        verify(traiter).traiter(calme);
        verify(traiter, never()).traiter(prepare);
    }
}
