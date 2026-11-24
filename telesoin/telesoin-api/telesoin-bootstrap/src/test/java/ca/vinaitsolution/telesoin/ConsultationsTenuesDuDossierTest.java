package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConsultationTenue;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 5.8 (ADR-0076) : seules les consultations closes, de la période, réalisent une occurrence. */
@DisplayName("Consultations tenues, lues au dossier de santé (critère 5.8)")
class ConsultationsTenuesDuDossierTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final Instant NEUF_HEURES = Instant.parse("2027-03-01T14:00:00Z");

    private static Consultation consulter(Instant realisee, boolean close) {
        Consultation consultation = Consultation.consigner(new Consultation.Ouverture(LOUISE, ICI,
                new IdentifiantValeur(UUID.randomUUID()), "Suivi de plaie", realisee, "inf.a", null, null, null),
                MAINTENANT);
        if (close) {
            consultation.clore(new Consultation.Conclusion("Plaie propre", new ValeurDeReferentiel(
                    new IdentifiantValeur(UUID.randomUUID()), ICI, "niveau-d-urgence", "ROUTINE",
                    new Libelles("Routine", "Routine"), 1, true, null, new TreeMap<>(), null), null),
                    new Consultation.ContexteFige(null, null, null), MAINTENANT);
        }
        return consultation;
    }

    @Test
    @DisplayName("closes et dans la période, de la plus ancienne à la plus récente; ouvertes ou hors période, écartées")
    void lire() {
        Consultation tardive = consulter(NEUF_HEURES.plusSeconds(7200), true);
        Consultation matinale = consulter(NEUF_HEURES, true);
        Consultation ouverte = consulter(NEUF_HEURES.plusSeconds(3600), false);
        Consultation veille = consulter(NEUF_HEURES.minusSeconds(86_400), true);
        DepotConsultations depot = mock(DepotConsultations.class);
        ContexteAutorisation contexte = new ContexteAutorisation("inf.a", ICI, Set.of(), Set.of());
        when(depot.duDossier(eq(contexte), eq(LOUISE), anyInt())).thenReturn(List.of(tardive, ouverte, veille,
                matinale));

        List<ConsultationTenue> lues = new ConsultationsTenuesDuDossier(depot).deLUsager(contexte, LOUISE,
                new Intervalle(Instant.parse("2027-03-01T05:00:00Z"), Instant.parse("2027-03-02T05:00:00Z")));

        assertThat(lues).extracting(ConsultationTenue::consultation)
                .containsExactly(matinale.identifiant(), tardive.identifiant());
        assertThat(lues.getFirst().motif()).isEqualTo("Suivi de plaie");
        assertThat(lues.getFirst().auteur()).isEqualTo("inf.a");
    }
}
