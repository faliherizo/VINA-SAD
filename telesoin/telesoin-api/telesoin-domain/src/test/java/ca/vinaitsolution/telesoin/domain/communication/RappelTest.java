package ca.vinaitsolution.telesoin.domain.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le rappel envoyé à l'usager pour une mesure attendue.
 *
 * <p>Le ton du message est une décision clinique, pas cosmétique : un rappel préventif et un
 * constat de retard n'appellent pas la même réaction, et intervertir les deux formulations
 * inquiéterait un usager qui n'a rien manqué.
 */
@DisplayName("Rappel de mesure")
class RappelTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant ECHEANCE = Instant.parse("2026-08-01T09:00:00Z");

    private static MesureAttendue attendue() {
        return MesureAttendue.planifier(new PlanificationMesure(USAGER, CIUSSS,
                Parametre.SATURATION_OXYGENE, ECHEANCE, Duration.ofHours(2), 3));
    }

    @Test
    @DisplayName("il n'est en retard qu'une fois la fenêtre de tolérance dépassée")
    void enRetardApresLaFenetre() {
        MesureAttendue occurrence = attendue();
        Instant finDeFenetre = occurrence.fenetre().fin();

        assertThat(Rappel.depuis(occurrence, finDeFenetre).enRetard())
                .as("à l'instant même où la fenêtre se ferme, rien n'est encore manqué")
                .isFalse();
        assertThat(Rappel.depuis(occurrence, finDeFenetre.plusSeconds(1)).enRetard()).isTrue();
        assertThat(Rappel.depuis(occurrence, ECHEANCE.minusSeconds(3600)).enRetard()).isFalse();
    }

    @Test
    @DisplayName("il reprend l'usager, l'établissement, le paramètre et l'échéance de l'occurrence")
    void reprendLOccurrence() {
        MesureAttendue occurrence = attendue();

        Rappel rappel = Rappel.depuis(occurrence, ECHEANCE);

        assertThat(rappel.occurrence()).isEqualTo(occurrence.identifiant());
        assertThat(rappel.usager()).isEqualTo(USAGER);
        assertThat(rappel.etablissement()).isEqualTo(CIUSSS);
        assertThat(rappel.parametre()).isEqualTo(Parametre.SATURATION_OXYGENE);
        assertThat(rappel.echeance()).isEqualTo(ECHEANCE);
    }

    @Test
    @DisplayName("le message annonce l'échéance à venir, ou constate l'absence de réception")
    void leMessageSuitLaSituation() {
        MesureAttendue occurrence = attendue();

        assertThat(Rappel.depuis(occurrence, ECHEANCE.minusSeconds(1800)).message())
                .isEqualTo("C'est bientôt l'heure de votre mesure de saturation en oxygène.");
        assertThat(Rappel.depuis(occurrence, occurrence.fenetre().fin().plusSeconds(1)).message())
                .isEqualTo("Votre mesure de saturation en oxygène n'a pas encore été reçue.");
    }

    @Test
    @DisplayName("sa pertinence est décidée par le réglage de l'établissement, non par lui-même")
    void pertinenceDelegueeAuReglage() {
        /*
         * La borne vivait ici, en dur : douze heures de part et d'autre. Elle laissait passer les
         * rappels de trois heures du matin et ne se corrigeait qu'en recompilant. Le rappel ne
         * décide donc plus : il demande à l'horaire de son établissement.
         */
        Rappel rappel = Rappel.depuis(attendue(), ECHEANCE);
        ReglageDesRappels reglage = ReglageDesRappels.parDefaut(CIUSSS, ZoneId.of("America/Toronto"));

        assertThat(rappel.estPertinentA(ECHEANCE, reglage))
                .isEqualTo(reglage.autorise(ECHEANCE, ECHEANCE));
        assertThat(rappel.estPertinentA(ECHEANCE.plus(Duration.ofDays(2)), reglage))
                .as("deux jours après, aucun réglage ne l'autorise")
                .isFalse();
    }

    @Test
    @DisplayName("sans réglage, aucun rappel n'est présenté")
    void sansReglage() {
        // Un réglage absent est une anomalie d'assemblage, non un état de service. Présenter les
        // rappels « au cas où » les enverrait à n'importe quelle heure.
        assertThat(Rappel.depuis(attendue(), ECHEANCE).estPertinentA(ECHEANCE, null)).isFalse();
    }

    @Test
    @DisplayName("le retard ne se mesure que s'il y en a un")
    void retard() {
        MesureAttendue occurrence = attendue();
        Instant tardif = occurrence.fenetre().fin().plus(Duration.ofHours(3));

        assertThat(Rappel.depuis(occurrence, ECHEANCE).retard(ECHEANCE)).isEmpty();
        assertThat(Rappel.depuis(occurrence, tardif).retard(tardif))
                .contains(Duration.between(ECHEANCE, tardif));
    }
}
