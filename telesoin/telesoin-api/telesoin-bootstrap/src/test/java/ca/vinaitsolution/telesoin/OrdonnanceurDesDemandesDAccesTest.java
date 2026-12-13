package ca.vinaitsolution.telesoin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.TraiterLesDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Ordonnanceur des demandes d'accès : un passage par établissement en service, rien pour les autres. */
@DisplayName("Ordonnanceur des demandes d'accès au portail (US-650)")
class OrdonnanceurDesDemandesDAccesTest {

    @Test
    @DisplayName("chaque établissement en service est traité, qu'il ait des demandes ou non; celui en préparation, non")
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
        TraiterLesDemandesDAcces traiter = mock(TraiterLesDemandesDAcces.class);
        when(traiter.traiter(actif)).thenReturn(new TraiterLesDemandesDAcces.Bilan(1, 2, 1));
        when(traiter.traiter(calme)).thenReturn(new TraiterLesDemandesDAcces.Bilan(0, 0, 0));

        new OrdonnanceurDesDemandesDAcces(etablissements, traiter).traiterLesDemandes();

        verify(traiter).traiter(actif);
        verify(traiter).traiter(calme);
        verify(traiter, never()).traiter(prepare);
    }
}
