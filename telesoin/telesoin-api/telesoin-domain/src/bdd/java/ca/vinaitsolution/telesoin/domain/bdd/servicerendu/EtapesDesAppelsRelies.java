package ca.vinaitsolution.telesoin.domain.bdd.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelTenu;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConsultationTenue;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDAppel;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Étapes des appels reliés aux occurrences planifiées (critère 5.8, US-430, ADR-0074). */
public class EtapesDesAppelsRelies {

    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final Map<String, IdentifiantUsager> USAGERS = Map.of(
            "Louise", new IdentifiantUsager(new UUID(3, 1)), "Marcel", new IdentifiantUsager(new UUID(3, 2)));

    private OccurrencePrevue prevue;
    private AppelTenu appel;
    private RegleMetierViolee refus;
    private boolean relie;

    private static Instant a(String jour, String heure) {
        return LocalDate.parse(jour).atTime(LocalTime.parse(heure)).atZone(FUSEAU).toInstant();
    }

    @Etantdonné("une occurrence d'appel planifiée avec Louise le {string}")
    public void occurrence(String jour) {
        prevue = new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), new IdentifiantEtablissement("SQ-CN"),
                new IdentifiantEquipe(new UUID(8, 1)), Optional.of(USAGERS.get("Louise")), LocalDate.parse(jour),
                new Intervalle(a(jour, "09:00"), a(jour, "09:30")), false, Set.of("inf.a"),
                new IdentifiantValeur(new UUID(1, 1)), "Téléphone", Duration.ofMinutes(30), Optional.empty(),
                Optional.empty());
    }

    @Etantdonné("un appel avec {string} le {string}, conversation de {string} à {string}")
    public void appel(String usager, String jour, String debut, String fin) {
        appel = new AppelTenu(UUID.randomUUID(), USAGERS.get(usager), a(jour, debut).minusSeconds(60),
                Optional.of(a(jour, debut)), Optional.of(a(jour, fin)), true);
    }

    @Etantdonné("un appel sans réponse avec {string} le {string}")
    public void sansReponse(String usager, String jour) {
        appel = new AppelTenu(UUID.randomUUID(), USAGERS.get(usager), a(jour, "11:00"), Optional.empty(),
                Optional.empty(), false);
    }

    private ConsultationTenue consultation;

    @Etantdonné("une consultation avec {string} le {string} à {string}")
    public void consultation(String usager, String jour, String heure) {
        consultation = new ConsultationTenue(UUID.randomUUID(), USAGERS.get(usager), a(jour, heure), "Suivi", "inf.a");
    }

    @Quand("on relie la consultation à l'occurrence")
    public void relierLaConsultation() {
        try {
            LienDeConsultation.exigerCompatible(prevue, consultation,
                    consultation.realiseeA().atZone(FUSEAU).toLocalDate());
            relie = true;
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }

    @Quand("on relie l'appel à l'occurrence")
    public void relier() {
        try {
            LienDAppel.exigerCompatible(prevue, appel, appel.ouvertA().atZone(FUSEAU).toLocalDate());
            relie = true;
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }

    @Alors("l'appel est relié")
    public void estRelie() {
        assertThat(relie).isTrue();
        assertThat(refus).isNull();
    }

    @Alors("la conversation dure {int} minutes")
    public void dure(int minutes) {
        assertThat(appel.conversation()).map(conversation -> conversation.duree().toMinutes()).contains((long) minutes);
    }

    @Alors("la liaison est refusée : {string}")
    public void refusee(String raison) {
        assertThat(refus).isNotNull().hasMessageContaining(raison);
    }

    @Alors("l'appel n'a aucune conversation")
    public void aucuneConversation() {
        assertThat(appel.conversation()).isEmpty();
    }
}
