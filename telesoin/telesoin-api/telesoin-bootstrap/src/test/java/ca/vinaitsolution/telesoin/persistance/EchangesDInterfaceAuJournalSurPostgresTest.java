package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.interfacage.EchangesDInterfaceAuJournal;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Devis 16.13 et 18.13 (ADR-0135, US-521) sur PostgreSQL : le journal d'interface branché dans l'application verse
 * chaque échange au journal d'utilisation chaîné de l'établissement, par ses références, sous le seul cloisonnement de
 * cet établissement — comme un message reçu sur un fil d'écoute HL7.
 */
@DisplayName("Échanges d'interface au journal d'utilisation, sur PostgreSQL (Devis 16.13, ADR-0135)")
class EchangesDInterfaceAuJournalSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotMessagesDInterface journalDInterface;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("par défaut, un message reçu figure au journal d'interface et au journal d'utilisation, sans contenu")
    void auxDeuxJournaux() {
        assertThat(journalDInterface).isInstanceOf(EchangesDInterfaceAuJournal.class);
        IdentifiantEtablissement ici = nouvelEtablissement();
        Instant recu = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        MessageDInterface message = new MessageDInterface(UUID.randomUUID(), ici, "adt-essai",
                DirectionDeMessage.ENTRANT, new MessageDInterface.Provenance("SIC", "ADT^A03", "MSG-" + ici.code(), "2.5",
                Optional.empty()), recu, "empreinte", List.of(MessageDInterface.Traitement.traite(
                "Congé versé : Tremblay Louise", "systeme", recu)));

        boolean consigne = cloisonnement.restreindreA(ici, () -> journalDInterface.consigner(message, new byte[] {1}));

        assertThat(consigne).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from message_d_interface where identifiant = ?", Integer.class,
                message.identifiant())).isOne();
        List<Map<String, Object>> entrees = jdbc.queryForList("select auteur, usager_id, precision_de_l_acte "
                + "from journal_utilisation where etablissement = ? and acte = 'CONSIGNER_UN_ECHANGE_D_INTERFACE'",
                ici.code());
        assertThat(entrees).singleElement().satisfies(entree -> {
            assertThat(entree).containsEntry("auteur", "systeme");
            assertThat(entree.get("usager_id")).isNull();
            assertThat((String) entree.get("precision_de_l_acte")).contains("MSG-" + ici.code(), "ENTRANT", "SIC",
                    message.identifiant().toString()).doesNotContain("Tremblay");
        });
    }
}
