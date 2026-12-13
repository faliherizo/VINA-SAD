package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.communication.FaireSonnerLesAppareils;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-634 : la sonnerie part hors de la requête, restreinte à l'établissement de l'appel; ses pannes ne remontent pas. */
@DisplayName("Sonnerie des appareils : effet de bord asynchrone et cloisonné (US-634)")
class SonnerieDesAppareilsTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final String USAGER = "11111111-1111-4111-8111-111111111111";
    private static final UUID APPEL = UUID.fromString("0bd6c2f4-5b1e-4f3c-9a4e-3f4b8d2a1c11");
    private static final Instant OUVERT_A = Instant.parse("2027-11-15T12:00:00Z");

    private final FaireSonnerLesAppareils faire = mock(FaireSonnerLesAppareils.class);
    private final CloisonnementDeLaBase cloisonnement = mock(CloisonnementDeLaBase.class);
    private final List<Runnable> taches = new ArrayList<>();

    @SuppressWarnings("unchecked")
    private SonnerieDesAppareils sonnerie() {
        when(cloisonnement.restreindreA(eq(CAPITALE), any())).thenAnswer(appel ->
                ((Supplier<Object>) appel.getArgument(1)).get());
        return new SonnerieDesAppareils(faire, cloisonnement, taches::add);
    }

    private static PasserUnAppel.VueAppel vue(String identifiant, String etat) {
        return new PasserUnAppel.VueAppel(identifiant, USAGER, "n-1", "Suivi", true, etat, etat, "inf.tremblay",
                OUVERT_A, null, List.of("inf.tremblay"), null, null, false);
    }

    @Test
    @DisplayName("l'annonce part sur l'exécuteur, sous l'établissement de l'appel, avec l'état de la vue")
    void annonce() {
        SonnerieDesAppareils sonnerie = sonnerie();
        FaireSonnerLesAppareils.AppelAnnonce attendue = new FaireSonnerLesAppareils.AppelAnnonce(APPEL,
                IdentifiantUsager.de(USAGER), EtatAppel.OUVERT, true, "inf.tremblay", OUVERT_A);
        when(faire.annoncer(CAPITALE, attendue)).thenReturn(new FaireSonnerLesAppareils.Bilan(1, 0, 0));

        sonnerie.annoncer(CAPITALE, vue(APPEL.toString(), "OUVERT"));
        verify(faire, never()).annoncer(any(), any());
        taches.forEach(Runnable::run);

        verify(faire).annoncer(CAPITALE, attendue);
        verify(cloisonnement).restreindreA(eq(CAPITALE), any());
    }

    @Test
    @DisplayName("une vue incomplète, un exécuteur saturé ou une panne ne remontent jamais au geste")
    void effetDeBord() {
        SonnerieDesAppareils sonnerie = sonnerie();
        sonnerie.annoncer(CAPITALE, vue("a-1", "OUVERT"));
        sonnerie.annoncer(CAPITALE, vue(APPEL.toString(), "INCONNU"));
        assertThat(taches).isEmpty();

        when(faire.annoncer(any(), any())).thenThrow(new IllegalStateException("base indisponible"));
        sonnerie.annoncer(CAPITALE, vue(APPEL.toString(), "TERMINE"));
        taches.forEach(Runnable::run);
        verify(faire).annoncer(eq(CAPITALE), any());

        new SonnerieDesAppareils(faire, cloisonnement, tache -> {
            throw new RejectedExecutionException("pleine");
        }).annoncer(CAPITALE, vue(APPEL.toString(), "OUVERT"));
    }
}
