package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Clés composites et relecture des entités du lot h-12b (US-609-h12b, ADR-0259) que les SGBD ne montrent pas : la clé
 * qu'un traitement de message ou une réservation de statistique donne à Spring Data est faite de ses seules
 * composantes, et un code d'erreur que la table HL7 retenue ne connaît plus se relit absent. L'écriture et la lecture
 * elles-mêmes sont éprouvées par le contrat commun aux deux SGBD.
 */
@DisplayName("Entités JPA du journal des interfaces et des statistiques I-CLSC : clés composites et relecture")
class EntitesDuJournalEtDesStatistiquesICLSCJpaTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("H12B");
    private static final Instant LE = Instant.parse("2026-12-13T10:00:00.000001Z");

    private static MessageDInterface message(UUID identifiant) {
        MessageDInterface recu = new MessageDInterface(identifiant, ICI, "adt", DirectionDeMessage.ENTRANT,
                new MessageDInterface.Provenance("SIC", "ADT^A08", "M-1", "2.5.1", Optional.empty()), LE,
                "a".repeat(64), List.of(new MessageDInterface.Traitement(StatutDeMessage.EN_ERREUR, CodeDAccuse.AE,
                Optional.of(CodeDErreurHl7.IDENTIFIANT_INCONNU), "PID", "Usager inconnu", "systeme", LE)));
        return recu.reprendre(MessageDInterface.Traitement.traite("Fait.", "inf.roy", LE.plusSeconds(1)));
    }

    @Test
    @DisplayName("un traitement : sa clé est son message et son rang; il se relit tel qu'il a été consigné")
    void traitementDeMessage() {
        UUID identifiant = UUID.randomUUID();
        MessageDInterface repris = message(identifiant);

        TraitementDeMessageJpa reception = TraitementDeMessageJpa.de(repris, 1);
        TraitementDeMessageJpa reprise = TraitementDeMessageJpa.de(repris, 2);

        assertThat(reception.getId()).isEqualTo(new TraitementDeMessageJpa.Cle(identifiant, 1));
        assertThat(reprise.getId()).isEqualTo(new TraitementDeMessageJpa.Cle(identifiant, 2));
        assertThat(reception.messageId()).isEqualTo(identifiant);
        assertThat(List.of(reception.versDomaine(), reprise.versDomaine())).isEqualTo(repris.traitements());
    }

    @Test
    @DisplayName("un code d'erreur que la table HL7 retenue ne connaît pas se relit absent, le reste intact")
    void codeDErreurInconnu() throws ReflectiveOperationException {
        TraitementDeMessageJpa traitement = TraitementDeMessageJpa.de(message(UUID.randomUUID()), 1);
        Field code = TraitementDeMessageJpa.class.getDeclaredField("codeDErreur");
        code.setAccessible(true);
        code.set(traitement, "999");

        MessageDInterface.Traitement relu = traitement.versDomaine();

        assertThat(relu.code()).isEmpty();
        assertThat(relu.statut()).isEqualTo(StatutDeMessage.EN_ERREUR);
        assertThat(relu.segment()).isEqualTo("PID");
    }

    @Test
    @DisplayName("une réservation de statistique : sa clé est l'établissement et la clé du fait")
    void reservationDeStatistique() {
        FaitDeLotICLSCJpa reservation = FaitDeLotICLSCJpa.reserve("H12B", "SRV-VER:1", "CTRL-1", UUID.randomUUID());

        assertThat(reservation.getId()).isEqualTo(new FaitDeLotICLSCJpa.Cle("H12B", "SRV-VER:1"));
        assertThat(reservation.isNew()).isTrue();
    }
}
